import reference from "../../../apps/backend/docker/transfer-realm/realm-interwallets.json" with { type: "json" };
import { createFlows, inspectFlows } from "./flows.mjs";

const web = reference.clients.find(
  (client) => client.clientId === "interwallets-web",
);
const service = reference.clients.find(
  (client) => client.clientId === "transfer-service",
);
const policy = [
  "otpPolicyType",
  "otpPolicyAlgorithm",
  "otpPolicyDigits",
  "otpPolicyPeriod",
];

function check(condition, name) {
  if (!condition) throw new Error("Configuración incompatible: " + name);
}

function sameSet(actual, expected) {
  return (
    actual.length === expected.length &&
    expected.every((item) => actual.includes(item))
  );
}

function checkClient(actual, expected) {
  for (const key of [
    "enabled",
    "publicClient",
    "serviceAccountsEnabled",
    "standardFlowEnabled",
    "directAccessGrantsEnabled",
  ]) {
    check(actual[key] === expected[key], expected.clientId + "." + key);
  }
  check(
    sameSet(actual.defaultClientScopes, expected.defaultClientScopes),
    expected.clientId + ".scopes",
  );
  if (expected === service) {
    check(
      !actual.implicitFlowEnabled &&
        !actual.authorizationServicesEnabled &&
        !actual.fullScopeAllowed &&
        !actual.optionalClientScopes?.length,
      "permisos técnicos",
    );
  }
}

function checkMapper(actual, expected) {
  check(
    actual?.protocolMapper === expected.protocolMapper &&
      Object.entries(expected.config).every(
        ([key, value]) => actual.config[key] === value,
      ),
    expected.name,
  );
}

async function inspect(api) {
  const realm = await api("");
  check(
    ["browser", reference.browserFlow].includes(realm.browserFlow),
    "flujo de inicio existente",
  );
  for (const key of policy) check(realm[key] === reference[key], key);

  const clients = await api("/clients");
  const currentWeb = clients.find((client) => client.clientId === web.clientId);
  const currentService = clients.find(
    (client) => client.clientId === service.clientId,
  );
  check(currentWeb, web.clientId);
  checkClient(currentWeb, web);
  const missingMappers = web.protocolMappers.filter((expected) => {
    const actual = currentWeb.protocolMappers.find(
      (mapper) => mapper.name === expected.name,
    );
    if (actual) checkMapper(actual, expected);
    return !actual;
  });

  const scopes = await api("/client-scopes");
  const missingScopes = [];
  for (const name of service.defaultClientScopes) {
    const actual = scopes.find((scope) => scope.name === name);
    if (!actual) {
      check(name !== "basic", name);
      missingScopes.push(
        reference.clientScopes.find((scope) => scope.name === name),
      );
    } else if (name !== "basic") {
      check(
        actual.protocol === "openid-connect" &&
          actual.attributes?.["include.in.token.scope"] === "true",
        name,
      );
    }
  }
  if (currentService) {
    checkClient(currentService, service);
    for (const spec of service.protocolMappers) {
      checkMapper(
        currentService.protocolMappers.find(
          (mapper) => mapper.name === spec.name,
        ),
        spec,
      );
    }
  }

  const write = scopes.find((scope) => scope.name === "transfers:write");
  check(
    write?.attributes?.["include.in.token.scope"] === "true",
    "transfers:write",
  );
  const mapping = "/client-scopes/" + write.id + "/scope-mappings";
  const roles = await api(mapping);
  const role = await api("/roles/wallet-user");
  check(!Object.keys(roles.clientMappings ?? {}).length, "roles adicionales");
  const assigned = roles.realmMappings ?? [];
  check(
    !assigned.length || (assigned.length === 1 && assigned[0].id === role.id),
    "wallet-user",
  );
  const installed = await inspectFlows(api, reference);
  check(
    installed || realm.browserFlow === "browser",
    "flujo activo incompleto",
  );
  return {
    realm,
    currentWeb,
    currentService,
    missingScopes,
    missingMappers,
    mapping,
    role,
    restrict: !assigned.length,
    installed,
  };
}

// Calcula todas las incompatibilidades antes de enviar la primera modificación.
export async function reconcile(api, { apply = false, secret } = {}) {
  const state = await inspect(api);
  const actions = [];
  const add = (name, execute) => actions.push({ name, execute });
  for (const scope of state.missingScopes) {
    add(scope.name, () => api("/client-scopes", "POST", scope));
  }
  if (!state.currentService) {
    add(service.clientId, () =>
      api("/clients", "POST", {
        ...service,
        secret,
        fullScopeAllowed: false,
        optionalClientScopes: [],
        implicitFlowEnabled: false,
        authorizationServicesEnabled: false,
      }),
    );
  }
  for (const mapper of state.missingMappers) {
    add(mapper.name, () =>
      api(
        "/clients/" + state.currentWeb.id + "/protocol-mappers/models",
        "POST",
        mapper,
      ),
    );
  }
  if (state.restrict) {
    add("transfers:write", () =>
      api(state.mapping + "/realm", "POST", [state.role]),
    );
  }
  if (!state.installed) add("iw-browser", () => createFlows(api, reference));
  if (apply && actions.length) {
    check(/^[A-Za-z0-9_-]{32,128}$/.test(secret ?? ""), "secreto técnico");
    for (const action of actions) await action.execute();
    check((await reconcile(api)).length === 0, "cambios sin aplicar");
  }
  return actions.map((action) => action.name);
}

// Separar el cambio del login permite ensayar el acceso de recuperación primero.
export async function switchLogin(api, enable) {
  const target = enable ? reference.browserFlow : "browser";
  if (enable)
    check((await reconcile(api)).length === 0, "preparación incompleta");
  const current = (await api("")).browserFlow;
  check(
    ["browser", reference.browserFlow].includes(current),
    "flujo desconocido",
  );
  if (current !== target) await api("", "PUT", { browserFlow: target });
  check((await api("")).browserFlow === target, "cambio de flujo");
}
