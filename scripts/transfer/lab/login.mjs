import assert from "node:assert/strict";
import { createHash, createHmac, randomBytes } from "node:crypto";
import { createRequire } from "node:module";
import { setTimeout as delay } from "node:timers/promises";

const { chromium } = createRequire(import.meta.url)(process.env.IW_PLAYWRIGHT);

function otp(secret) {
  const counter = Buffer.alloc(8);
  counter.writeBigUInt64BE(BigInt(Math.floor(Date.now() / 30000)));
  const bytes = createHmac("sha1", secret).update(counter).digest();
  return String(
    (bytes.readUInt32BE(bytes[19] & 15) & 0x7fffffff) % 1000000,
  ).padStart(6, "0");
}

async function authenticate(browser, lab, username, previous) {
  const page = await browser.newPage();
  page.setDefaultTimeout(30000);
  let stage = "autorización";
  let status;
  page.on("response", (response) => {
    if (response.request().isNavigationRequest()) status = response.status();
  });
  const issuer = lab.base + "/realms/interwallets";
  const endpoint = issuer + "/protocol/openid-connect";
  const verifier = randomBytes(32).toString("base64url");
  const state = randomBytes(24).toString("hex");
  const params = new URLSearchParams({
    client_id: "interwallets-web",
    response_type: "code",
    scope: "openid",
    redirect_uri: lab.callback,
    acr_values: "2",
    state,
    code_challenge_method: "S256",
    code_challenge: createHash("sha256").update(verifier).digest("base64url"),
  });
  await page.route("**/*", (route) => {
    const url = new URL(route.request().url());
    if (url.origin + url.pathname === lab.callback) return route.continue();
    return url.origin === lab.base ? route.continue() : route.abort();
  });
  try {
    await page.goto(endpoint + "/auth?" + params, {
      waitUntil: "domcontentloaded",
    });
    stage = "credenciales";
    await page.locator("#username").fill(username);
    await page.locator("#password").fill(lab.password);
    await page.locator("#kc-login").click();
    stage = previous ? "rechazo del OTP" : "enrolamiento";
    const secret =
      previous?.secret ??
      (await page.locator('input[name="totpSecret"]').inputValue());
    assert.ok(secret);
    if (previous) {
      await page.locator("#otp").fill("invalid");
      await page.locator("#kc-login").click();
      await page
        .locator(
          '#otp[aria-invalid="true"], #input-error-otp-code, .kc-feedback-text, .pf-v5-c-helper-text__item-text',
        )
        .first()
        .waitFor();
      assert.equal(new URL(page.url()).origin, lab.base);
      // Nunca reutilizar el intervalo de enrolamiento.
      const remaining = previous.nextInterval - Date.now();
      if (remaining > 0) await delay(remaining + 500);
    } else {
      await page.locator("#userLabel").fill("iw-lab");
    }
    if (Date.now() % 30000 > 27500) await delay(2600);
    const nextInterval = (Math.floor(Date.now() / 30000) + 1) * 30000;
    stage = "envío del OTP";
    await page.locator(previous ? "#otp" : "#totp").fill(otp(secret));
    const submit = previous
      ? page.locator("#kc-login")
      : page
          .locator("form")
          .filter({ has: page.locator("#totp") })
          .locator("[type=submit]")
          .first();
    await submit.click();
    stage = "retorno OIDC";
    await page.waitForURL((url) => url.origin + url.pathname === lab.callback, {
      waitUntil: "domcontentloaded",
    });
    assert.equal(status, 200);
    stage = "validación del token";
    const result = new URL(page.url()).searchParams;
    assert.ok(result.get("state") === state && result.has("code"));
    const response = await fetch(endpoint + "/token", {
      method: "POST",
      redirect: "error",
      signal: AbortSignal.timeout(10000),
      body: new URLSearchParams({
        client_id: "interwallets-web",
        client_secret: lab.clientSecret,
        grant_type: "authorization_code",
        code: result.get("code"),
        redirect_uri: lab.callback,
        code_verifier: verifier,
      }),
    });
    assert.equal(response.status, 200);
    const { access_token } = await response.json();
    const claims = JSON.parse(
      Buffer.from(access_token.split(".")[1], "base64url"),
    );
    assert.equal(claims.iss, issuer);
    assert.equal(String(claims.acr), "2");
    assert.ok(
      Number.isInteger(claims.otp_verified_at) &&
        Math.abs(Date.now() / 1000 - claims.otp_verified_at) < 60,
    );
    const scopes = claims.scope.split(" ");
    assert.ok(scopes.includes("accounts:read"));
    assert.equal(
      scopes.includes("transfers:write"),
      username === "wallet.user",
    );
    return { secret, nextInterval };
  } catch (error) {
    // Los errores de navegación pueden incluir la URL con parámetros de sesión.
    throw new Error(
      "Acceso de laboratorio fallido en " +
        stage +
        " (" +
        error.name +
        ", HTTP " +
        status +
        ")",
    );
  } finally {
    await page.context().close();
  }
}

export async function verifyLogin(api, lab) {
  const username = "lab.viewer";
  await api("/users", "POST", {
    username,
    enabled: true,
    emailVerified: true,
    email: "viewer@example.invalid",
    firstName: "Lab",
    lastName: "Viewer",
    credentials: [{ type: "password", value: lab.password, temporary: false }],
  });
  const [viewer] = await api("/users?exact=true&username=" + username);
  await api("/users/" + viewer.id + "/role-mappings/realm", "POST", [
    await api("/roles/wallet-viewer"),
  ]);
  const browser = await chromium.launch({
    channel: "chrome",
    headless: true,
    args: ["--no-proxy-server"],
  });
  try {
    const secret = await authenticate(browser, lab, "wallet.user");
    console.log("OK: enrolamiento TOTP y permiso del titular");
    await authenticate(browser, lab, username);
    console.log("OK: lector con TOTP sin permiso de escritura");
    await authenticate(browser, lab, "wallet.user", secret);
    console.log(
      "OK: nueva sesión, rechazo de código inválido y acceso con TOTP",
    );
  } finally {
    await browser.close();
    await api("/users/" + viewer.id, "DELETE");
  }
}
