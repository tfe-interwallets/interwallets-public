export const SESSION_MAX_AGE_SECONDS = 30 * 60;

export type SessionState = {
  userId?: string;
  accessTokenExpiresAt?: number;
  error?: string;
};

export function isSessionActive(
  session: SessionState | null | undefined,
  nowSeconds = Math.floor(Date.now() / 1000),
) {
  return Boolean(
    session?.userId &&
      !session.error &&
      typeof session.accessTokenExpiresAt === "number" &&
      session.accessTokenExpiresAt > nowSeconds,
  );
}
