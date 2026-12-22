import { execFileSync } from "node:child_process";
import { generateKeyPairSync, randomBytes, randomUUID } from "node:crypto";
import { setTimeout as delay } from "node:timers/promises";
import { fileURLToPath } from "node:url";
import { createServer } from "node:http";
import { once } from "node:events";

const randomSecret = () => randomBytes(32).toString("hex");
const image = "iwverify-keycloak:phase73";

export function credentials() {
  const pair = generateKeyPairSync("ed25519");
  return {
    TRANSFER_CLIENT_SECRET: randomSecret(),
    IW_BROKER_ADMIN: randomSecret(),
    IW_BROKER_TRANSFER: randomSecret(),
    IW_BROKER_CONSENT: randomSecret(),
    IW_BROKER_GATEWAY: randomSecret(),
    IW_BROKER_AUDIT: randomSecret(),
    TRANSFER_GRANT_PRIVATE_KEY: pair.privateKey
      .export({ format: "der", type: "pkcs8" })
      .toString("base64"),
    TRANSFER_GRANT_PUBLIC_KEY: pair.publicKey
      .export({ format: "der", type: "spki" })
      .toString("base64"),
  };
}

function docker(args, env = {}) {
  const context = process.platform === "win32" ? "desktop-linux" : "default";
  return execFileSync("docker", ["--context", context, ...args], {
    encoding: "utf8",
    env: { ...process.env, ...env },
    timeout: 90000,
  }).trim();
}

async function request(url, options = {}) {
  const response = await fetch(url, {
    redirect: "error",
    signal: AbortSignal.timeout(10000),
    ...options,
  });
  if (!response.ok)
    throw new Error(
      `Keycloak ${options.method ?? "GET"} ${new URL(url).pathname}: HTTP ${response.status}`,
    );
  const body = await response.text();
  return body ? JSON.parse(body) : null;
}

async function connect(base, password) {
  const token = (realm, params) =>
    request(`${base}/realms/${realm}/protocol/openid-connect/token`, {
      method: "POST",
      body: new URLSearchParams(params),
    });
  const admin = await token("master", {
    username: "lab-admin",
    password,
    grant_type: "password",
    client_id: "admin-cli",
  });
  return {
    api: (path, method = "GET", body) =>
      request(base + "/admin/realms/interwallets" + path, {
        method,
        headers: {
          Authorization: "Bearer " + admin.access_token,
          "Content-Type": "application/json",
        },
        body: JSON.stringify(body),
      }),
    clientToken: (secret) =>
      token("interwallets", {
        client_id: "transfer-service",
        client_secret: secret,
        grant_type: "client_credentials",
      }),
  };
}

// Leer solo el realm sintético en memoria. El volumen anónimo se elimina con el laboratorio.
function offlineConfig(id) {
  docker(["stop", "--time", "30", id]);
  const data = docker([
    "run",
    "--rm",
    "--network=none",
    "--pull=never",
    "--volumes-from",
    id,
    "--entrypoint",
    "/bin/bash",
    image,
    "-ec",
    "/opt/keycloak/bin/kc.sh export --realm interwallets --users skip --dir /tmp/lab >/dev/null && cat /tmp/lab/interwallets-realm.json",
  ]);
  try {
    return JSON.parse(data).authenticatorConfig;
  } catch {
    throw new Error("Exportación local de Keycloak inválida");
  }
}

// Sin URL externa, deploy/.env ni credenciales de producción.
export async function withLab(test) {
  // Un redirect HTTP puede continuar sin pasar por el interceptor de Playwright.
  const callback = createServer((req, res) => {
    const valid =
      req.method === "GET" &&
      req.url.startsWith("/api/auth/callback/keycloak?");
    res.writeHead(valid ? 200 : 404, {
      "Content-Type": "text/plain",
      "Cache-Control": "no-store",
      "Referrer-Policy": "no-referrer",
    });
    res.end(valid ? "OK" : "");
  });
  callback.listen(0, "127.0.0.1");
  await once(callback, "listening");
  try {
    return await runKeycloak(
      test,
      "http://127.0.0.1:" + callback.address().port,
    );
  } finally {
    callback.close();
    callback.closeAllConnections();
  }
}

async function runKeycloak(test, webUrl) {
  const name = "iw-activation-" + randomUUID();
  const realm = fileURLToPath(
    new URL("../../../apps/backend/docker/keycloak", import.meta.url),
  );
  const env = {
    KC_BOOTSTRAP_ADMIN_USERNAME: "lab-admin",
    KC_BOOTSTRAP_ADMIN_PASSWORD: randomSecret(),
    INTERWALLETS_TEST_USER_PASSWORD: randomSecret(),
    INTERWALLETS_WEB_CLIENT_SECRET: randomSecret(),
    INTERWALLETS_WEB_URL: webUrl,
  };
  const id = docker(
    [
      "run",
      "--detach",
      "--pull=never",
      "--name",
      name,
      "--publish",
      "127.0.0.1::8080",
      "--volume",
      "/opt/keycloak/data",
      "--mount",
      `type=bind,source=${realm},target=/opt/keycloak/data/import,readonly`,
      ...Object.keys(env).flatMap((key) => ["--env", key]),
      image,
      "start-dev",
      "--import-realm",
    ],
    env,
  );
  try {
    const address = docker(["port", id, "8080/tcp"]);
    if (!/^127\.0\.0\.1:\d+$/.test(address))
      throw new Error("Puerto de prueba inesperado");
    const base = "http://" + address;
    for (let attempt = 0; attempt < 90; attempt++) {
      const ready = await fetch(base + "/realms/interwallets", {
        redirect: "error",
        signal: AbortSignal.timeout(2000),
      }).catch(() => null);
      if (ready?.ok) {
        await test(await connect(base, env.KC_BOOTSTRAP_ADMIN_PASSWORD), {
          base,
          password: env.INTERWALLETS_TEST_USER_PASSWORD,
          clientSecret: env.INTERWALLETS_WEB_CLIENT_SECRET,
          callback: env.INTERWALLETS_WEB_URL + "/api/auth/callback/keycloak",
        });
        return offlineConfig(id);
      }
      await delay(1000);
    }
    throw new Error("Keycloak local no respondió");
  } finally {
    docker(["rm", "--force", "--volumes", id]);
  }
}
