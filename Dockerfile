# The Screen & Steps server, for Dokploy or any Docker host.
#
#   docker build -t screen-and-steps .
#   docker run -p 3000:3000 -v screen-and-steps:/data screen-and-steps
#
# Without DATABASE_URL the server keeps its data in PGlite under /data (mount a volume
# there). Set DATABASE_URL=postgres://… to use PostgreSQL instead.

ARG NODE_VERSION=22
ARG DENO_VERSION=2.9.8

FROM denoland/deno:bin-${DENO_VERSION} AS deno

# ---- Build: install with Deno (deno.lock), bundle with Nitro ----
FROM node:${NODE_VERSION}-slim AS build
COPY --from=deno /deno /usr/local/bin/deno
WORKDIR /app

COPY package.json deno.lock ./
COPY packages/server/package.json packages/server/
RUN deno install --frozen

COPY tsconfig.json ./
COPY packages/server packages/server
RUN deno task build

# ---- Run: the bundled output only ----
FROM node:${NODE_VERSION}-slim
ENV NODE_ENV=production \
    PORT=3000 \
    PGLITE_DIR=/data/pglite
WORKDIR /app

COPY --from=build --chown=node:node /app/packages/server/.output ./.output
RUN mkdir -p /data && chown node:node /data
VOLUME /data
USER node

EXPOSE 3000
HEALTHCHECK --interval=30s --timeout=5s --start-period=20s --retries=3 \
  CMD node -e "fetch('http://127.0.0.1:' + (process.env.PORT || 3000) + '/api/health').then(r => process.exit(r.ok ? 0 : 1), () => process.exit(1))"

CMD ["node", ".output/server/index.mjs"]
