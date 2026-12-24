// Only for the disposable Compose project created by verify.ps1.
const { randomUUID } = require("node:crypto");
const { readFileSync } = require("node:fs");
const assert = require("node:assert/strict");

async function verify() {
  const issuer = new URL(process.env.AUTH_KEYCLOAK_ISSUER);
  assert.equal(issuer.hostname, "keycloak");
  assert.equal(issuer.protocol, "https:");
  const admin = JSON.parse(readFileSync(0, "utf8"));
  async function call(url, options, expected = 200) {
    const response = await fetch(url, { ...options, redirect: "error", signal: AbortSignal.timeout(8000) });
    assert.equal(response.status, expected, new URL(url).pathname + " returned " + response.status);
    return response;
  }
  const form = fields => ({ method: "POST", body: new URLSearchParams(fields) });
  const adminSession = async () => (await call(issuer.origin + "/realms/master/protocol/openid-connect/token",
    form({ client_id: "admin-cli", grant_type: "password", username: admin.user, password: admin.password }))).json();
  let master = await adminSession();
  function manage(path, method = "GET", body, status) {
    return call(issuer.origin + "/admin/realms/interwallets/" + path, {
      method, body: JSON.stringify(body),
      headers: { Authorization: "Bearer " + master.access_token, "Content-Type": "application/json" }
    }, status);
  }
  const client = { client_id: "session-test", client_secret: randomUUID() };
  await manage("clients", "POST", {
    clientId: client.client_id, secret: client.client_secret, standardFlowEnabled: false,
    directAccessGrantsEnabled: true, protocol: "openid-connect", fullScopeAllowed: true,
    protocolMappers: [{ name: "audience", protocol: "openid-connect", protocolMapper: "oidc-audience-mapper",
      config: { "included.custom.audience": "interwallets-api", "access.token.claim": "true" } }]
  }, 201);
  const role = await (await manage("roles/wallet-user")).json();
  const oidc = issuer.href + "/protocol/openid-connect/";
  async function createActor(username) {
    const password = randomUUID();
    const created = await manage("users", "POST", {
      username, firstName: "Test", lastName: "Session", email: username + "@example.invalid",
      enabled: true, emailVerified: true, credentials: [{ type: "password", value: password, temporary: false }]
    }, 201);
    const id = created.headers.get("location").split("/").pop();
    const path = "users/" + id + "/role-mappings/realm";
    await manage(path, "POST", [role], 204);
    return { id, path, username, password };
  }
  async function session(username) {
    const { path, password } = await createActor(username);
    const tokens = await (await call(oidc + "token",
      form({ ...client, username, password, grant_type: "password", scope: "openid" }))).json();
    return { path, tokens };
  }
  async function check({ tokens }, expected) {
    const claims = JSON.parse(Buffer.from(tokens.access_token.split(".")[1], "base64url"));
    assert.ok(claims.exp * 1000 > Date.now() + 10000);
    await call("https://api-gateway:8080/health-secured", {
      headers: { Authorization: "Bearer " + tokens.access_token }
    }, expected);
  }
  // The archive test restarts the gateway immediately before this check.
  // gitleaks false positive: an internal health URL, not a credential (see .gitleaks.toml).
  for (let i = 0; i < 60; i++) {
    const ready = await fetch("https://api-gateway:8081/actuator/health",
      { signal: AbortSignal.timeout(2000) }).catch(() => null);
    if (ready?.ok) break;
    await new Promise(resolve => setTimeout(resolve, 1000));
  }
  const closed = await session("logout-test");
  const changed = await session("role-test");
  const control = await session("control-test");
  for (const item of [closed, changed, control]) await check(item, 200);
  await call(oidc + "logout", form({ ...client, refresh_token: closed.tokens.refresh_token }), 204);
  await check(closed, 401);
  await check(control, 200);
  await manage(changed.path, "DELETE", [role], 204);
  await check(changed, 401);
  await check(control, 200);
  console.log("T-19 initial=200,200,200 logout=401 roleRemoved=401 control=200,200 unexpired=true");

  // T-01 is deliberately confined to a newly created fixture in this disposable realm.
  const policy = await (await manage("")).json();
  assert.equal(policy.bruteForceProtected, true);
  assert.equal(policy.permanentLockout, false);
  assert.equal(policy.failureFactor, 5);
  assert.equal(policy.waitIncrementSeconds, 60);
  assert.equal(policy.eventsEnabled, true);
  assert.ok(policy.enabledEventTypes.includes("USER_DISABLED_BY_TEMPORARY_LOCKOUT"));
  const actor = await createActor("lockout-" + randomUUID());
  const state = async () => (await manage("attack-detection/brute-force/users/" + actor.id)).json();
  const wait = ms => new Promise(resolve => setTimeout(resolve, ms));
  async function expectFailures(count) {
    for (let i = 0; i < 40; i++) {
      const current = await state();
      if (current.numFailures === count) return current;
      await wait(125);
    }
    throw new Error("Unexpected lockout counter");
  }
  const login = { ...client, username: actor.username, grant_type: "password", scope: "openid" };
  const valid = () => form({ ...login, password: actor.password });
  assert.equal((await state()).disabled, false);
  // One fixed negative fixture. Test the configured threshold, independently of quick-login protection.
  for (const count of [1, 2, 3, 4, 5]) {
    const negative = form({ ...login, password: "invalid-fixture" });
    const result = await call(oidc + "token", negative, 400);
    assert.equal((await result.json()).error, "invalid_grant");
    const observed = await expectFailures(count);
    assert.equal(observed.disabled, count === 5, "unexpected lock state at " + count);
    if (count < 5) await wait(policy.quickLoginCheckMilliSeconds + 150);
  }
  const locked = await state();
  const duration = locked.failedLoginNotBefore - Math.floor(locked.lastFailure / 1000);
  assert.equal(duration, 60);
  const denied = await call(oidc + "token", valid(), 400);
  assert.equal((await denied.json()).error, "invalid_grant");
  await check(control, 200);
  console.log("T-01 threshold=5 priorLocks=0 locked=true durationSeconds=60 validWhileLocked=400 control=200");

  // Wait for the IAM's own deadline. No reset or administrative unlock.
  await wait(locked.failedLoginNotBefore * 1000 - Date.now() + 1200);
  master = await adminSession();
  assert.equal((await state()).disabled, false);
  const recovered = await (await call(oidc + "token", valid())).json();
  await check({ tokens: recovered }, 200);
  assert.equal((await expectFailures(0)).disabled, false);
  const events = await (await manage("events?user=" + actor.id)).json();
  const own = events.filter(event => event.userId === actor.id);
  const errors = own.filter(event => event.type === "LOGIN_ERROR");
  const failures = errors.filter(event => event.error === "invalid_user_credentials");
  const rejection = errors.filter(event => event.error === "user_temporarily_disabled");
  const blocked = own.filter(event => event.type === "USER_DISABLED_BY_TEMPORARY_LOCKOUT");
  const success = own.filter(event => event.type === "LOGIN");
  console.log("T-01 invalid=%d lockEvents=%d blockedErrors=%d logins=%d",
    failures.length, blocked.length, rejection.length, success.length);
  assert.deepEqual([failures.length, blocked.length, rejection.length, success.length], [5, 1, 1, 1]);
  assert.ok(blocked[0].time <= rejection[0].time && rejection[0].time < success[0].time);
  assert.ok(success[0].time >= locked.failedLoginNotBefore * 1000);
  console.log("T-01 autoRecovery=200 gateway=200 failuresAfterLogin=0 auditVerified=true");
}

verify().catch(error => {
  console.error("Session verification", error.code === "ERR_ASSERTION" ? error.message : error.name);
  process.exitCode = 1;
});
