const { chromium } = require(process.env.IW_PLAYWRIGHT);
const { createHmac, randomUUID } = require("node:crypto");
const assert = require("node:assert/strict");
const base = process.env.WEB_PUBLIC_URL;
const timings = [];
const privacyMode = process.argv[4] === "privacy";
const auditMode = privacyMode || process.argv[4] === "audit";
const privacy = require("./privacy-check");
const responses = { success: privacy.counter(), error: privacy.counter() };
const pending = [];
let unreadable = 0;

async function inspectResponse(response) {
  const stats = response.ok() ? responses.success : responses.error;
  const body = await response.text();
  const area = new URL(response.url()).pathname.split("/")[3];
  const category = ["balances", "movements", "transfers", "providers"].includes(area) ? area : "other";
  stats[category] = (stats[category] || 0) + 1;
  privacy.inspectResponse(stats, category, response.headers(), body);
}

function observe(page) {
  if (!privacyMode) return;
  page.on("response", response => {
    if (response.url().startsWith(base + "/api/bff/")) {
      pending.push(inspectResponse(response).catch(() => { unreadable++; }));
    }
  });
}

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

async function openLogin(page) {
  await page.goto(base + "/login");
  await page.getByRole("button", { name: /Ingresar con Keycloak/ }).click();
}

async function verifyFailedLogin(browser) {
  const page = await browser.newPage();
  try {
    await openLogin(page);
    await page.waitForURL(url => url.origin === process.env.KEYCLOAK_PUBLIC_URL);
    assert.equal(new URL(page.url()).hostname, "keycloak");
    await page.locator("#username").fill("wallet.user");
    await page.locator("#password").fill(randomUUID());
    const rejected = page.waitForResponse(
      (response) =>
        response.request().isNavigationRequest() &&
        response.request().method() === "POST" &&
        new URL(response.url()).origin === process.env.KEYCLOAK_PUBLIC_URL,
    );
    await page.locator("#kc-login").click();
    assert.ok([200, 401, 403].includes((await rejected).status()));
    // verify.ps1 checks LOGIN_ERROR in the event store independently of the realm theme.
    console.error("Intento de autenticación fallida completado");
  } finally {
    await page.close();
  }
}

async function login(page, user = "wallet.user") {
  observe(page);
  await openLogin(page);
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
  if (privacyMode) await inspectResponse(response);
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

async function verifyLogout(page) {
  await page.getByRole("button", { name: /Menú de perfil/ }).click();
  await page.getByRole("menuitem", { name: /Cerrar sesión/ }).click();
  await page.waitForURL((url) =>
    url.pathname.endsWith("/protocol/openid-connect/logout") ||
    (url.origin === base && url.pathname === "/login"),
  );
  if (new URL(page.url()).hostname === "keycloak") {
    await page.locator("#kc-logout, form[action*='logout'] input[type=submit]").first().click();
  }
  await page.waitForURL(base + "/login**");
  assert.equal((await request(page, "transfers/accounts")).status(), 401);
  console.error("Cierre de sesión y rechazo posterior del BFF verificados");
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
  if (privacyMode) {
    assert.ok(accounts.length > 0 && accounts.every(item => /^\*{4}\d{4}$/.test(item.maskedRef)));
    console.error("T-05 masked=" + accounts.length);
    const readIds = async () => {
      const result = await request(page, "movements?page=0&size=10");
      assert.equal(result.status(), 200);
      const history = await result.json();
      assert.equal(history.unavailableProviders.length, 0);
      const openingAccounts = accounts.filter(item => item.maskedRef.endsWith("0003"));
      assert.equal(openingAccounts.length, 2);
      for (const item of openingAccounts) {
        assert.ok(history.movements.some(movement => movement.accountId === item.id));
      }
      const ids = history.movements.map(movement => movement.id);
      assert.ok(ids.every(id => /^[A-Za-z0-9_-]{43}$/.test(id)));
      assert.equal(new Set(ids).size, ids.length);
      return ids;
    };
    const ids = await readIds();
    // Keep the identifiers out of assertion output even on failure.
    const repeated = await readIds();
    assert.ok(ids.length === repeated.length && ids.every((id, index) => id === repeated[index]));
    console.error("T-05 stableOpaqueIds=" + ids.length + " openingAccounts=2");
  }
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
    args: ["--host-resolver-rules=MAP keycloak 127.0.0.1", "--no-proxy-server",
      "--ignore-certificate-errors-spki-list=" + ["web", "keycloak"].map(name => {
        const { X509Certificate, createHash } = require("node:crypto");
        const cert = new X509Certificate(require("node:fs").readFileSync(
          require("node:path").join(process.env.IW_TLS_DIR, name, "cert.pem")));
        return createHash("sha256").update(cert.publicKey.export({ type: "spki", format: "der" })).digest("base64");
      }).join(",")],
  });
  try {
    if (auditMode) await verifyFailedLogin(browser);
    const page = await browser.newPage();
    page.on("response", (r) => {
      if (r.status() >= 400)
        console.error("HTTP", r.status(), new URL(r.url()).pathname);
    });
    await run(page);
    if (auditMode) await verifyLogout(page);
    if (privacyMode) {
      await Promise.all(pending);
      privacy.report("responses/success", responses.success);
      privacy.report("responses/error", responses.error);
      console.error("T-05 unreadable=" + unreadable);
      if (unreadable || process.exitCode) process.exitCode = 5;
    }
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
