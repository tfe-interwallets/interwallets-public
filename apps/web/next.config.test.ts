import { expect, it } from "vitest";
import nextConfig from "./next.config";

it("disables the framework identification header", () => {
  expect(nextConfig.poweredByHeader).toBe(false);
});
