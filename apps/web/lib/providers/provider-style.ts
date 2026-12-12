/**
 * Integración 3 (opción C): the only fixed part of the provider list in the front is its colour. Names, accounts,
 * currencies and amounts come from the backend. Adding a provider is one line here; an unknown provider still
 * renders, with the neutral colour.
 */
const providerColors: Record<string, string> = {
  "sim-a": "bg-success",
  "sim-b": "bg-accent",
  // [OE7-EXTENSION] sim-c stays out of the reference version (two providers, B-22). Add it in the OE7 extension:
  // "sim-c": "bg-destructive-surface",

  // [MOCK-DEMO-INACTIVO] Legacy demo catalog (Sauce/Junco/Ceibo), still used by Transferencias and the quick guide.
  sauce: "bg-success",
  junco: "bg-accent",
  ceibo: "bg-destructive-surface",
};

const neutralColor = "bg-secondary";

/** Background class of a provider avatar; neutral for providers without a configured colour. */
export function providerColor(id: string) {
  return providerColors[id] ?? neutralColor;
}

/** Avatar letter: the first letter of the visible name. */
export function providerInitial(name: string) {
  return name.trim().charAt(0).toLocaleUpperCase("es-AR") || "?";
}
