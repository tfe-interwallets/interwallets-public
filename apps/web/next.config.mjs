// @ts-check
import { join } from "node:path";

/** @type {import("next").NextConfig} */
const nextConfig = {
  output:
    process.env.NEXT_OUTPUT_MODE === "standalone" ? "standalone" : undefined,
  outputFileTracingRoot: join(import.meta.dirname, "../.."),
};

export default nextConfig;
