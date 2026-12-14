import { fileURLToPath } from "node:url";
import { defineConfig } from "vitest/config";

export default defineConfig({
  resolve: {
    // Same "@/*" alias as apps/web/tsconfig.json, so tests can import the modules that use it.
    alias: { "@": fileURLToPath(new URL(".", import.meta.url)) },
  },
  // Component tests render with React's automatic JSX runtime, as Next does.
  esbuild: { jsx: "automatic" },
  test: {
    environment: "node",
    include: ["apps/web/**/*.test.{ts,tsx}"],
    coverage: {
      provider: "v8",
      reporter: ["text-summary", "lcov"],
      reportsDirectory: "apps/web/coverage",
      include: ["apps/web/{app,components,lib}/**/*.{ts,tsx}"],
      exclude: ["**/*.test.{ts,tsx}"],
    },
  },
});
