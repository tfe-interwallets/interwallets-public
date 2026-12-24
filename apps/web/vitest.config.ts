import { fileURLToPath } from "node:url";
import { defineConfig } from "vitest/config";

export default defineConfig({
  resolve: {
    // Same "@/*" alias as apps/web/tsconfig.json, so tests can import the modules that use it.
    alias: { "@": fileURLToPath(new URL(".", import.meta.url)) },
  },
  // Component tests render with React's automatic JSX runtime, as Next does.
  // Vitest 4 runs on Vite 8, which transforms with oxc and ignores the old `esbuild` option.
  oxc: { jsx: { runtime: "automatic" } },
  test: {
    environment: "node",
    include: ["apps/web/**/*.test.{ts,tsx}"],
    coverage: {
      provider: "v8",
      reporter: ["text-summary", "lcov"],
      reportsDirectory: "apps/web/coverage",
      // proxy.ts sits at the app root (Next requires it there), outside app/components/lib.
      include: [
        "apps/web/{app,components,lib}/**/*.{ts,tsx}",
        "apps/web/proxy.ts",
      ],
      exclude: ["**/*.test.{ts,tsx}"],
    },
  },
});
