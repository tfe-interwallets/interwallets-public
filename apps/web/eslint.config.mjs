import nextVitals from "eslint-config-next/core-web-vitals";
import nextTypeScript from "eslint-config-next/typescript";
import prettier from "eslint-config-prettier/flat";
import { defineConfig } from "eslint/config";

export default defineConfig([
  { ignores: ["public/mockServiceWorker.js"] },
  ...nextVitals,
  ...nextTypeScript,
  prettier,
]);
