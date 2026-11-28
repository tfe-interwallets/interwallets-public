# syntax=docker/dockerfile:1
FROM node:24.22.3-trixie-slim AS base
WORKDIR /app

FROM base AS dependencies
COPY package.json pnpm-lock.yaml pnpm-workspace.yaml ./
COPY apps/web/package.json apps/web/package.json
RUN --mount=type=cache,target=/root/.npm \
    --mount=type=cache,target=/pnpm/store \
    npm install --global "$(node --print 'require("./package.json").packageManager')" \
    && pnpm --filter web... install --frozen-lockfile --store-dir=/pnpm/store

FROM dependencies AS build
COPY apps/web/ apps/web/
ENV NEXT_TELEMETRY_DISABLED=1
RUN mkdir -p apps/web/public \
    && NEXT_OUTPUT_MODE=standalone pnpm --filter web exec next build

FROM gcr.io/distroless/cc-debian13:nonroot@sha256:29ee70762214fe8190cea04ef1c0a84a8365879e047ce8f911ae5a5ab2355fa2 AS runtime
WORKDIR /app
COPY --from=base /usr/local/bin/node /usr/local/bin/node
ENV NODE_ENV=production \
    NEXT_TELEMETRY_DISABLED=1 \
    HOSTNAME=0.0.0.0 \
    PORT=3000

COPY --from=build --chown=65532:65532 /app/apps/web/.next/standalone/ ./
COPY --from=build --chown=65532:65532 /app/apps/web/.next/static/ ./apps/web/.next/static/
COPY --from=build --chown=65532:65532 /app/apps/web/public/ ./apps/web/public/

USER 65532:65532
EXPOSE 3000
HEALTHCHECK --interval=5s --timeout=3s --start-period=15s --retries=5 \
    CMD ["/usr/local/bin/node", "-e", "fetch('http://127.0.0.1:3000/').then(r => process.exit(r.ok ? 0 : 1), () => process.exit(1))"]
CMD ["/usr/local/bin/node", "apps/web/server.js"]
