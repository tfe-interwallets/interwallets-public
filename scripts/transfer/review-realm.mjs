import { readFile } from "node:fs/promises";
import { homedir } from "node:os";
import { join } from "node:path";
import { pathToFileURL } from "node:url";
import { reconcile } from "./lab/activation.mjs";

const base = "https://auth.interwallets.cloud/admin/realms/interwallets";
const resources = new Set([
  "",
  "/clients",
  "/client-scopes",
  "/roles/wallet-user",
  "/authentication/flows",
]);

export function readOnly(token, transport = fetch) {
  if (!token || /\s/.test(token))
    throw new Error("Token de lectura no disponible");
  return async (path, method = "GET") => {
    const allowed =
      resources.has(path) ||
      /^\/client-scopes\/[a-f0-9-]{36}\/scope-mappings$/.test(path) ||
      /^\/authentication\/flows\/iw-(browser|steps|login|totp)\/executions$/.test(
        path,
      ) ||
      /^\/authentication\/config\/[a-f0-9-]{36}$/.test(path);
    if (method !== "GET" || !allowed)
      throw new Error("Operación fuera del inventario");
    const response = await transport(base + path, {
      method: "GET",
      redirect: "error",
      signal: AbortSignal.timeout(10000),
      headers: { Authorization: "Bearer " + token },
    });
    if (!response.ok) throw new Error("Lectura administrativa rechazada");
    return response.json();
  };
}

if (
  process.argv[1] &&
  import.meta.url === pathToFileURL(process.argv[1]).href
) {
  try {
    const token = await readFile(
      join(homedir(), "interwallets", "private", "transfer-review.token"),
      "utf8",
    );
    const actions = await reconcile(readOnly(token.trim()));
    console.log("Cambios propuestos", actions.length, actions.join(", "));
    console.log(
      "Revisar por separado roles efectivos, titularidad y campos ocultos.",
    );
  } catch {
    console.error(
      "Revisión incompleta. Verificar acceso de lectura, vigencia y compatibilidad del realm.",
    );
    process.exitCode = 1;
  }
}
