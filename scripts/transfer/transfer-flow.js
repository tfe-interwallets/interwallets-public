const { chromium } = require(process.env.IW_PLAYWRIGHT);
const { createHmac, randomUUID } = require("node:crypto");
const assert = require("node:assert/strict");
const base = process.env.WEB_PUBLIC_URL;
const timings = [];

function otp(secret) {
  const counter = Buffer.alloc(8);
  counter.writeBigUInt64BE(BigInt(Math.floor(Date.now() / 30000)));
  const bytes = createHmac("sha1", Buffer.from(secret))
    .update(counter)
    .digest();
  return String(
    (bytes.readUInt32BE(bytes[19] & 15) & 0x7fffffff) % 1000000,
  ).padStart(6, "0");
}

async function login(page, user = "wallet.user") {
  await page.goto(base + "/login");
  await page.getByRole("button", { name: /Ingresar con Keycloak/ }).click();
  await page.locator("#username").fill(user);
  await page
    .locator("#password")
    .fill(process.env.INTERWALLETS_TEST_USER_PASSWORD);
  await page.locator("#kc-login").click();
  await page.waitForFunction(
    () =>
      document.querySelector('input[name="totpSecret"]') ||
      location.pathname === "/balances",
  );
  if (new URL(page.url()).pathname === "/balances") return;
  const secret = await page.locator('input[name="totpSecret"]').inputValue();
  await page.locator("#totp").fill(otp(secret));
  await page.locator("#userLabel").fill("synthetic");
  await page.locator("button[type=submit],input[type=submit]").first().click();
  await page.waitForURL(base + "/balances**");
}

async function request(page, path, body, key) {
  const response = await page.request.fetch(base + "/api/bff/" + path, {
    method: body ? "POST" : "GET",
    data: body,
    headers: { Origin: base, ...(key ? { "Idempotency-Key": key } : {}) },
  });
  return response;
}

// RF-30: prepare two independent intents before submitting either one.
async function verifyConcurrency(page, account, destination) {
  const draft = { account, destination, cents: 30000 };
  const commands = [];
  for (let i = 0; i < 2; i++) {
    const key = randomUUID();
    const review = await request(page, "transfers/intents", draft, key);
    assert.equal(review.status(), 200, "concurrent review");
    const { intentId, currency } = await review.json();
    assert.equal(currency, "USD");
    assert.ok(intentId);
    commands.push({ key, body: { ...draft, intentId } });
  }

  const replies = await Promise.all(
    commands.map(({ key, body }) => request(page, "transfers", body, key)),
  );
  const orders = [];
  for (const reply of replies) {
    assert.equal(reply.status(), 200, "RF-30 requires two registered orders");
    const { transfer } = await reply.json();
    orders.push(transfer);
  }
  assert.notEqual(orders[0].id, orders[1].id);
  assert.deepEqual(orders.map((order) => order.status).sort(), [
    "completed",
    "rejected",
  ]);
  assert.equal(orders.find((order) => order.status === "rejected").rejection, "balance");
  const snapshot = await request(page, "transfers");
  assert.equal(snapshot.status(), 200);
  const { history } = await snapshot.json();
  for (const order of orders) {
    const saved = history.find((item) => item.id === order.id);
    assert.equal(saved?.status, order.status);
    assert.equal(saved.cents, draft.cents);
  }
}

async function run(page) {
  page.setDefaultTimeout(30000);
  await login(page);
  console.error("Sesión iniciada");
  await page.goto(base + "/transfers");
  let ready;
  for (let attempt = 0; attempt < 12; attempt++) {
    ready = await request(page, "transfers");
    if (ready.ok()) break;
    await page.waitForTimeout(2000);
  }
  assert.equal(ready.status(), 200, "transfer history HTTP " + ready.status());
  if (process.env.TRANSFER_INTEGRATED !== "true") {
    const demo = await request(
      page,
      "transfers",
      { account: "sauce-main", destination: "junco-main", cents: 10000 },
      randomUUID(),
    );
    assert.equal(demo.status(), 200, "demo");
    console.log("DEMO");
    return;
  }
  if (process.argv[2] === "All") {
    const read = await request(page, "providers/sim-a/link", { scope: "READ" });
    assert.ok(read.ok(), "initial READ HTTP " + read.status());
    const catalog = await request(page, "transfers/accounts");
    assert.deepEqual(
      await catalog.json(),
      [],
      "READ must not authorize payments",
    );
    const reader = await page.context().browser().newPage();
    try {
      await login(reader, "wallet.reader");
      const denied = await request(
        reader,
        "transfers/intents",
        { account: randomUUID(), destination: randomUUID(), cents: 10000 },
        randomUUID(),
      );
      assert.equal(denied.status(), 403, "reader");
    } finally {
      await reader.close();
    }
  }
  for (const provider of ["sim-a", "sim-b"]) {
    const result = await request(page, "providers/" + provider + "/link", {
      scope: "TRANSFER",
    });
    assert.ok(result.ok(), "link " + provider + " HTTP " + result.status());
  }
  await page.reload();
  await page.locator("select").first().waitFor();
  const catalog = await request(page, "transfers/accounts");
  assert.equal(catalog.status(), 200);
  const accounts = await catalog.json();
  const pick = (provider, last) =>
    accounts.find(
      (a) => a.providerCode === provider && a.maskedRef.endsWith(last),
    ).id;
  const a = pick("sim-a", "0001"),
    b = pick("sim-b", "0003");
  const pairs = [[a, b]];
  if (process.argv[2] === "All") {
    const c = pick("sim-a", "0003"),
      d = pick("sim-a", "0002"),
      e = pick("sim-b", "0001");
    pairs.push([b, a], [a, c], [c, a], [d, e], [e, d]);
    const second = await page.context().browser().newPage();
    try {
      await login(second, "wallet.second");
      const linked = await request(second, "providers/sim-a/link", {
        scope: "TRANSFER",
      });
      assert.ok(linked.ok(), "link second user");
      const [foreign] = await (
        await request(second, "transfers/accounts")
      ).json();
      const denied = await request(
        page,
        "transfers/intents",
        { account: a, destination: foreign.id, cents: 10000 },
        randomUUID(),
      );
      assert.equal(denied.status(), 400, "foreign destination");
      assert.deepEqual(await denied.json(), { error: "account_unavailable" });
    } finally {
      await second.close();
    }
    for (const [destination, cents, error] of [
      [d, 10000, "currency_mismatch"],
      [a, 10000, "same_account"],
      [randomUUID(), 10000, "account_unavailable"],
      [b, 99999999999, "insufficient_funds"],
    ]) {
      const res = await request(
        page,
        "transfers/intents",
        { account: a, destination, cents },
        randomUUID(),
      );
      assert.equal(res.status(), 400, error);
      assert.deepEqual(await res.json(), { error });
    }
    const direct = await request(
      page,
      "transfers",
      { account: a, destination: b, cents: 10000 },
      randomUUID(),
    );
    assert.equal(direct.status(), 400);
  }
  for (const [source, destination] of pairs) {
    async function balances() {
      const res = await request(page, "balances");
      assert.equal(res.status(), 200, "balances");
      const data = await res.json();
      const accounts = data.providers.flatMap((p) => p.accounts);
      return [source, destination].map((id) => {
        const current = accounts.find((a) => a.accountId === id);
        assert.ok(
          current && Number.isSafeInteger(current.cents),
          "balance missing",
        );
        return current.cents;
      });
    }
    const before = await balances();
    await page.getByLabel("Cuenta de origen").selectOption(source);
    await page.getByLabel("Cuenta de destino").selectOption(destination);
    await page.getByLabel("Importe").fill("100");
    await page.getByRole("button", { name: "Revisar transferencia" }).click();
    const reply = page.waitForResponse(
      (r) =>
        r.url() === base + "/api/bff/transfers" &&
        r.request().method() === "POST",
    );
    await page.getByRole("button", { name: "Confirmar transferencia" }).click();
    const response = await reply;
    assert.equal(response.status(), 200);
    const { transfer } = await response.json();
    assert.equal(
      transfer.status,
      "completed",
      "estado " +
        transfer.status +
        " " +
        (transfer.rejection || transfer.nextAction || ""),
    );
    await page
      .locator("article code")
      .filter({ hasText: transfer.id })
      .first()
      .waitFor();
    const after = await balances();
    assert.deepEqual(
      after,
      [before[0] - 10000, before[1] + 10000],
      "balance deltas",
    );
    const retry = await request(
      page,
      "transfers",
      response.request().postDataJSON(),
      response.request().headers()["idempotency-key"],
    );
    assert.equal(retry.status(), 200, "idempotent retry");
    assert.equal((await retry.json()).transfer.id, transfer.id);
    if (process.env.IW_TRANSFER_TIMINGS) {
      // Chromium records the original POST, excluding the form and the idempotent replay.
      const { requestStart, responseEnd } = response.request().timing();
      assert.ok(
        requestStart >= 0 && responseEnd > requestStart,
        "HTTP timing unavailable",
      );
      const provider = (id) => accounts.find((item) => item.id === id).providerCode;
      timings.push({
        sample: timings.length + 1,
        source: provider(source),
        destination: provider(destination),
        durationMs: Number((responseEnd - requestStart).toFixed(3)),
      });
    }
    console.log(transfer.id);
  }
  if (process.argv[3] === "concurrency") {
    await verifyConcurrency(page, pick("sim-a", "0002"), pick("sim-b", "0001"));
  }
}

(async () => {
  const browser = await chromium.launch({
    channel: "chrome",
    headless: true,
    args: ["--host-resolver-rules=MAP keycloak 127.0.0.1", "--no-proxy-server"],
  });
  try {
    const page = await browser.newPage();
    page.on("response", (r) => {
      if (r.status() >= 400)
        console.error("HTTP", r.status(), new URL(r.url()).pathname);
    });
    await run(page);
    if (process.env.IW_TRANSFER_TIMINGS) {
      require("node:fs").writeFileSync(
        process.env.IW_TRANSFER_TIMINGS,
        JSON.stringify(timings, null, 2) + "\n",
        { flag: "wx" },
      );
    }
  } finally {
    await browser.close();
  }
})().catch((error) => {
  console.error(error.name, error.message.split("\n")[0].split("http")[0]);
  process.exitCode = 1;
});
