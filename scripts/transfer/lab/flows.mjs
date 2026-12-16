const root = "/authentication/flows";

function ensure(condition, label) {
  if (!condition) throw new Error("Flujo incompatible: " + label);
}

// Keycloak devuelve ejecuciones anidadas en orden de recorrido. Cada subflujo
// también puede consultarse individualmente para contrastar sus pasos directos.
export async function inspectFlows(api, reference) {
  const existing = await api(root);
  const expected = reference.authenticationFlows;
  const present = expected.filter((flow) =>
    existing.some((entry) => entry.alias === flow.alias),
  );
  if (!present.length) return false;
  ensure(
    present.some((flow) => flow.alias === reference.browserFlow),
    "instalación parcial",
  );
  for (const flow of expected) {
    const steps = (await api(root + "/" + flow.alias + "/executions")).filter(
      (item) => item.level === 0,
    );
    ensure(steps.length === flow.authenticationExecutions.length, flow.alias);
    for (const [index, spec] of flow.authenticationExecutions.entries()) {
      const step = steps[index];
      ensure(step.requirement === spec.requirement, flow.alias);
      if (spec.flowAlias) {
        ensure(
          step.flowId && step.displayName === spec.flowAlias,
          spec.flowAlias,
        );
      } else {
        ensure(step.providerId === spec.authenticator, spec.authenticator);
      }
      if (spec.authenticatorConfig) {
        const config = await api(
          "/authentication/config/" + step.authenticationConfig,
        );
        const desired = reference.authenticatorConfig.find(
          (c) => c.alias === spec.authenticatorConfig,
        );
        // Keycloak 26.8 enmascara esta opción. El ensayo la verifica en la exportación offline.
        ensure(
          config.alias === desired.alias &&
            Object.entries(desired.config).every(
              ([key, value]) =>
                config.config[key] === value ||
                (key === "loa-store-in-user-session" &&
                  config.config[key] === "**********"),
            ),
          desired.alias,
        );
      }
    }
  }
  return true;
}

export async function createFlows(api, reference) {
  const flows = reference.authenticationFlows;
  const top = flows.find((flow) => flow.alias === reference.browserFlow);
  await api(root, "POST", {
    alias: top.alias,
    providerId: top.providerId,
    topLevel: true,
  });

  async function populate(flow) {
    const path = root + "/" + flow.alias + "/executions";
    for (const spec of flow.authenticationExecutions) {
      const child = flows.find((item) => item.alias === spec.flowAlias);
      if (child) {
        await api(path + "/flow", "POST", {
          alias: child.alias,
          type: child.providerId,
          provider: "basic-flow",
        });
      } else {
        await api(path + "/execution", "POST", {
          provider: spec.authenticator,
        });
      }
      const steps = (await api(path)).filter((item) => item.level === 0);
      const step = steps.find((item) =>
        child
          ? item.displayName === child.alias
          : item.providerId === spec.authenticator,
      );
      ensure(step, flow.alias);
      if (step.requirement !== spec.requirement) {
        await api(path, "PUT", { ...step, requirement: spec.requirement });
      }
      if (spec.authenticatorConfig) {
        const config = reference.authenticatorConfig.find(
          (c) => c.alias === spec.authenticatorConfig,
        );
        await api(
          "/authentication/executions/" + step.id + "/config",
          "POST",
          config,
        );
      }
      if (child) await populate(child);
    }
  }
  await populate(top);
  await inspectFlows(api, reference);
}
