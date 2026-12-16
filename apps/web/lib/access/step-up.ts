export const defaultScope = "READ" as const;
export type LinkScope = "READ" | "TRANSFER";

export function needsOtp(ageSeconds: number) {
  return !Number.isFinite(ageSeconds) || ageSeconds < 0 || ageSeconds >= 300;
}

export function safeReturn(path: string) {
  return path === "/transfers" ? path : "/wallets";
}

export async function requestStepUp(returnPath: string) {
  const { verifyWithKeycloak } = await import("./sign-in");
  await verifyWithKeycloak(safeReturn(returnPath));
}
