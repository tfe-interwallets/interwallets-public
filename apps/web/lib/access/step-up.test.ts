import { describe, expect, it } from "vitest";
import { defaultScope, needsOtp, safeReturn } from "./step-up";

describe("requiresFreshOtp", () => {
  it("expires at the exact boundary and rejects future times", () => {
    expect(needsOtp(299)).toBe(false);
    expect(needsOtp(300)).toBe(true);
    expect(needsOtp(-1)).toBe(true);
    expect(defaultScope).toBe("READ");
  });

  it("allows only the two local workflows", () => {
    expect(safeReturn("/transfers")).toBe("/transfers");
    expect(safeReturn("//other.example")).toBe("/wallets");
    expect(safeReturn("/transfers?redirect=//a")).toBe("/wallets");
  });
});
