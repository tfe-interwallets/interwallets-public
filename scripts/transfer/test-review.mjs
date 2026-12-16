import test from "node:test";
import assert from "node:assert/strict";
import { readOnly } from "./review-realm.mjs";

test("solo permite GET al inventario fijo, sin redirecciones", async () => {
  let calls = 0;
  const api = readOnly("synthetic", async (url, options) => {
    calls++;
    assert.equal(
      url,
      "https://auth.interwallets.cloud/admin/realms/interwallets/clients",
    );
    assert.equal(options.method, "GET");
    assert.equal(options.redirect, "error");
    return Response.json([]);
  });
  for (const method of ["DELETE", "POST", "PUT", "PATCH"]) {
    await assert.rejects(api("/clients", method), /fuera del inventario/);
  }
  for (const path of [
    "/users",
    "/clients/../users",
    "https://example.invalid",
    "/clients?search=all",
  ]) {
    await assert.rejects(api(path), /fuera del inventario/);
  }
  assert.deepEqual(await api("/clients"), []);
  assert.equal(calls, 1);
});

test("falla sin acceso y no imprime la respuesta", async () => {
  assert.throws(() => readOnly(""));
  const api = readOnly(
    "synthetic",
    async () => new Response("private", { status: 403 }),
  );
  await assert.rejects(api(""), {
    message: "Lectura administrativa rechazada",
  });
});
