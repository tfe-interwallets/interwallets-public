import { join } from "node:path";
import { spawn, spawnSync, execFileSync } from "node:child_process";
import { generateKeyPairSync, randomUUID, sign } from "node:crypto";
import { createServer } from "node:http";
import { once } from "node:events";
import { readdirSync } from "node:fs";
import { setTimeout as delay } from "node:timers/promises";
import assert from "node:assert/strict";

// Resolve the JDK binary directly. Windows javapath can leave a child JVM behind.
const settings = spawnSync("java", ["-XshowSettings:properties", "-version"], {
  encoding: "utf8",
  windowsHide: true,
});
const home = settings.stderr?.match(/java\.home = (.+)/)?.[1].trim();
assert.ok(home, "JDK required");
const java = join(
  home,
  "bin",
  process.platform === "win32" ? "java.exe" : "java",
);

// Test-only OIDC issuer, temporary keys and synthetic subjects, bound to loopback.
const host = "127.0.0.1";
const url = (port) => "http://" + host + ":" + port;
const { publicKey, privateKey } = generateKeyPairSync("rsa", {
  modulusLength: 2048,
});
const jwk = {
  ...publicKey.export({ format: "jwk" }),
  kid: "oe7",
  use: "sig",
  alg: "RS256",
};
const oidc = createServer((req, res) => {
  res.setHeader("Content-Type", "application/json");
  res.end(
    JSON.stringify(
      req.url === "/keys"
        ? { keys: [jwk] }
        : {
            issuer,
            jwks_uri: issuer + "/keys",
            id_token_signing_alg_values_supported: ["RS256"],
          },
    ),
  );
});
oidc.listen(0, host);
await once(oidc, "listening");
const issuer = url(oidc.address().port);
const user = randomUUID(),
  other = randomUUID();
function token(sub) {
  const now = Math.floor(Date.now() / 1000);
  const enc = (o) => Buffer.from(JSON.stringify(o)).toString("base64url");
  const body =
    enc({ alg: "RS256", kid: "oe7", typ: "JWT" }) +
    "." +
    enc({
      sub,
      iss: issuer,
      aud: ["interwallets-api"],
      iat: now,
      exp: now + 180,
      acr: "2",
      otp_verified_at: now,
      scope: "openid profile accounts:read transfers:write",
      realm_access: { roles: ["wallet-user", "wallet-viewer"] },
    });
  return (
    body +
    "." +
    sign("RSA-SHA256", Buffer.from(body), privateKey).toString("base64url")
  );
}
const docker = (...args) =>
  execFileSync("docker", args, { encoding: "utf8", timeout: 30000 }).trim();
const children = [];
let db;
async function launch(name, extra = []) {
  const dir =
    "apps/backend/" +
    (name.startsWith("sim-") ? "simulators/" : "") +
    name +
    "/build/libs/";
  const jar = readdirSync(dir).find(
    (f) => f.endsWith(".jar") && !f.endsWith("-plain.jar"),
  );
  const proc = spawn(
    java,
    [
      "-Xmx192m",
      "-XX:TieredStopAtLevel=1",
      "-XX:ActiveProcessorCount=2",
      "-jar",
      dir + jar,
      "--server.address=" + host,
      "--server.port=0",
      "--management.server.port=0",
      "--management.server.address=" + host,
      "--eureka.client.enabled=false",
      "--management.tracing.enabled=false",
      "--app.transfer.integrated=true",
      "--spring.datasource.hikari.maximum-pool-size=3",
      ...extra,
    ],
    { windowsHide: true, env: { ...process.env, ...env } },
  );
  children.push(proc);
  let log = "";
  for (const stream of [proc.stdout, proc.stderr])
    stream.on("data", (chunk) => {
      log += chunk;
    });
  for (let i = 0; i < 240; i++) {
    const ports = [...log.matchAll(/Tomcat started on port (\d+)/g)].map((m) =>
      url(m[1]),
    );
    if (
      ports.length &&
      log.includes("Started ") &&
      (!name.startsWith("sim-") || ports.length === 2)
    ) {
      console.log(name, "ready");
      return ports;
    }
    if (proc.exitCode !== null) break;
    await delay(500);
  }
  throw Error(
    name +
      " failed: " +
      log
        .split("\n")
        .filter((line) => /Caused by:|ERROR|Exception/.test(line))
        .slice(-5)
        .join("\n"),
  );
}
const env = {
  KEYCLOAK_ISSUER_URI: issuer,
  TRANSFER_GRANT_PUBLIC_KEY: generateKeyPairSync("ed25519")
    .publicKey.export({ type: "spki", format: "der" })
    .toString("base64"),
  TRANSFER_PRIMARY_SUBJECT: user,
  TRANSFER_SECONDARY_SUBJECT: other,
  SPRING_DATASOURCE_USERNAME: "postgres",
  SPRING_DATASOURCE_PASSWORD: randomUUID(),
};
try {
  db = docker(
    "run",
    "--rm",
    "-d",
    "-p",
    "127.0.0.1::5432",
    "-e",
    "POSTGRES_PASSWORD=" + env.SPRING_DATASOURCE_PASSWORD,
    "postgres:17-alpine",
  );
  assert.match(db, /^[0-9a-f]{64}$/);
  const pg = docker("port", db, "5432/tcp").split(":").pop();
  for (let i = 0; i < 45; i++) {
    if (spawnSyncReady()) break;
    await delay(1000);
  }
  function spawnSyncReady() {
    try {
      return docker(
        "exec",
        db,
        "pg_isready",
        "-h",
        host,
        "-U",
        "postgres",
      ).includes("accepting connections");
    } catch {
      return false;
    }
  }
  const database = (name) => {
    docker("exec", db, "createdb", "-U", "postgres", name);
    return [
      "--spring.datasource.url=jdbc:postgresql://" +
        host +
        ":" +
        pg +
        "/" +
        name,
    ];
  };
  const [simA] = await launch("sim-a", database("sima"));
  const [simB] = await launch("sim-b", database("simb"));
  const [sim, admin] = await launch("sim-c", database("simc"));
  const [consent] = await launch("consent-service", database("consent"));
  const [integration] = await launch("integration-service", [
    ...database("integration"),
    "--app.providers.sim-a.base-url=" + simA,
    "--app.providers.sim-b.base-url=" + simB,
    "--app.providers.sim-c.base-url=" + sim,
  ]);
  const discovery = "--spring.cloud.discovery.client.simple.instances.";
  const [query] = await launch("query-service", [
    discovery + "consent-service[0].uri=" + consent,
    discovery + "integration-service[0].uri=" + integration,
  ]);
  async function api(path, body, expected = 200, sub = user) {
    const response = await fetch(path, {
      method: body ? "POST" : "GET",
      headers: {
        "Content-Type": "application/json",
        Authorization: "Bearer " + token(sub),
      },
      body: JSON.stringify(body),
      signal: AbortSignal.timeout(15000),
    });
    const result = await response.text();
    assert.equal(
      response.status,
      expected,
      path + " " + response.status + " " + result.slice(0, 400),
    );
    return JSON.parse(result);
  }
  const link = consent + "/api/consent/providers/sim-c/link";
  const linked = await api(link, { scope: "READ" }, 201);
  assert.equal(linked.supportsTransfers, false);
  assert.equal(linked.accounts.length, 2);
  assert.deepEqual(
    (await api(link, { scope: "READ" }, 201, other)).accounts,
    [],
  );
  await api(link, { scope: "TRANSFER" }, 400);
  const balances = () => api(query + "/api/queries/balances");
  const check = async () => {
    const result = await balances();
    assert.deepEqual(
      result.providers
        .find((p) => p.providerId === "sim-c")
        .accounts.map((a) => a.cents)
        .sort((a, b) => a - b),
      [152000, 8750000],
      JSON.stringify(result),
    );
  };
  await check();
  const movements = query + "/api/queries/movements";
  const history = await api(movements);
  assert.equal(history.movements.length, 3, JSON.stringify(history));
  assert.equal(
    (
      await api(
        movements + "?from=2026-01-15T12:00:00Z&to=2026-01-20T03:00:00Z",
      )
    ).movements.length,
    1,
  );
  for (const provider of ["sim-a", "sim-b"]) {
    const granted = await api(
      consent + "/api/consent/providers/" + provider + "/link",
      { scope: "TRANSFER" },
      201,
    );
    assert.equal(granted.scope, "TRANSFER");
  }
  const transferable = await api(
    consent + "/internal/consent/accounts?scope=TRANSFER",
  );
  assert.deepEqual(
    [...new Set(transferable.map((a) => a.providerCode))].sort(),
    ["sim-a", "sim-b"],
  );
  const availability = async (cStatus) => {
    const snapshot = await balances();
    assert.deepEqual(
      Object.fromEntries(
        snapshot.providers.map((p) => [p.providerId, p.status]),
      ),
      { "sim-a": "ok", "sim-b": "ok", "sim-c": cStatus },
    );
  };
  await availability("ok");
  await api(admin + "/sim-admin", { down: true });
  await availability("unavailable");
  await api(admin + "/sim-admin", { down: false });
  await availability("ok");
  await check();
  console.log(
    "PASS Sim-C: ownership, transfer rejection, balances, movements, time range, outage and recovery",
  );
} finally {
  for (const child of children) if (child.exitCode === null) child.kill();
  await Promise.all(
    children
      .filter((c) => c.exitCode === null && c.signalCode === null)
      .map((c) => once(c, "exit")),
  );
  oidc.close();
  if (db && /^[0-9a-f]{64}$/.test(db)) docker("stop", "-t", "2", db);
}
