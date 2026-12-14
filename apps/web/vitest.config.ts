import { defineConfig } from "vitest/config";

export default defineConfig({
  test: {
    environment: "node",
    include: ["apps/web/**/*.test.ts"],
    coverage: {
      provider: "v8",
      reporter: ["text-summary", "lcov"],
      reportsDirectory: "apps/web/coverage",
      include: ["apps/web/{app,components,lib}/**/*.{ts,tsx}"],
      exclude: ["**/*.test.ts"],
    },
  },
});
