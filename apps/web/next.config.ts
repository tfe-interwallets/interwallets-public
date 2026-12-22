import { join } from "node:path";
import type { NextConfig } from "next";

const nextConfig: NextConfig = {
  poweredByHeader: false,
  output:
    process.env.NEXT_OUTPUT_MODE === "standalone" ? "standalone" : undefined,
  outputFileTracingRoot: join(import.meta.dirname, "../.."),

  async redirects() {
    return [{ source: "/", destination: "/login", permanent: false }];
  },
};

export default nextConfig;
