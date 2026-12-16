import assert from "node:assert/strict";
import { credentials, withLab } from "./lab/keycloak.mjs";
import { reconcile, switchLogin } from "./lab/activation.mjs";
import reference from "../../apps/backend/docker/transfer-realm/realm-interwallets.json" with { type: "json" };
import { createPrivateKey, createPublicKey } from "node:crypto";
import { readOnly } from "./review-realm.mjs";

async function snapshot(api) {
  const users = await api("/users");
  const web = (await api("/clients?clientId=interwallets-web"))[0];
  return {
    users: users
      .filter((user) => !user.serviceAccountClientId)
      .map((user) => user.id)
      .sort(),
    client: web.id,
    redirects: web.redirectUris,
    origins: web.webOrigins,
  };
}

const configs = await withLab(async ({ api, clientToken }, lab) => {
  const initial = await snapshot(api);
  const bundle = credentials();
  assert.equal(new Set(Object.values(bundle)).size, 6);
  const privateKey = createPrivateKey({
    key: Buffer.from(bundle.TRANSFER_GRANT_PRIVATE_KEY, "base64"),
    format: "der",
    type: "pkcs8",
  });
  const derived = createPublicKey(privateKey)
    .export({ format: "der", type: "spki" })
    .toString("base64");
  assert.ok(derived === bundle.TRANSFER_GRANT_PUBLIC_KEY);
  const secret = bundle.TRANSFER_CLIENT_SECRET;
  // El transporte sustituido nunca sale del laboratorio.
  const read = readOnly("synthetic", async (url, options) => {
    assert.equal(options.method, "GET");
    const path = new URL(url).pathname.slice(
      "/admin/realms/interwallets".length,
    );
    return Response.json(await api(path));
  });
  const changes = await reconcile(read);
  console.log("Plan local", changes);
  assert.equal(changes.length, 7);
  await assert.rejects(switchLogin(read, true), /preparación incompleta/);
  await assert.rejects(
    reconcile(api, { apply: true, secret: "invalid" }),
    /secreto técnico/,
  );
  assert.deepEqual(await reconcile(api, { apply: true, secret }), changes);
  assert.deepEqual(await reconcile(read, { apply: true, secret }), []);
  assert.equal((await api("")).browserFlow, "browser");
  const { access_token: token } = await clientToken(secret);
  const claims = JSON.parse(Buffer.from(token.split(".")[1], "base64url"));
  assert.ok([claims.aud].flat().includes("interwallets-api"));
  assert.deepEqual(claims.scope.split(" ").sort(), [
    "consent:verify",
    "operations:lookup",
    "operations:resume",
  ]);
  await switchLogin(api, true);
  if (process.argv.includes("--login")) {
    const { verifyLogin } = await import("./lab/login.mjs");
    await verifyLogin(api, lab);
  }
  await switchLogin(api, false);
  assert.deepEqual(await snapshot(api), initial);
  const incompatible = async (path, method) => {
    const current = await read(path, method);
    return path === "" ? { ...current, otpPolicyDigits: 8 } : current;
  };
  await assert.rejects(
    reconcile(incompatible, { apply: true, secret }),
    /otpPolicyDigits/,
  );
  console.log(
    "OK: preparación idempotente, permisos, usuarios, cliente web y reversión del login",
  );
});

for (const expected of reference.authenticatorConfig) {
  const actual = configs.find((item) => item.alias === expected.alias);
  for (const [key, value] of Object.entries(expected.config)) {
    assert.ok(actual?.config[key] === value, expected.alias + "." + key);
  }
}
console.log("OK: configuración de niveles 1 y 2 verificada offline");
