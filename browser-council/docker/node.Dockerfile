# The Node image of the Compose recipe, shared by the clerk and the Archive, and the gallery's nginx
# image: the agentspaces-typescript workspace, installed and built here, with this example's tools and
# bundles on top.
#
# Build context: the AgentSpaces workspace root (compose.yaml sets `context: ../..`), because the image
# needs two sibling directories, agentspaces-typescript and agentspaces-example-apps/browser-council,
# and a context cannot reach above its own root. docker/node.Dockerfile.dockerignore keeps the rest of
# the workspace out of the context. `docker compose build` from the example directory needs nothing
# more than Docker. The layout under /workspace keeps tools/paths.mjs working: the example sits two
# directories below /workspace, beside agentspaces-typescript.
FROM node:22-bookworm-slim AS node
WORKDIR /workspace
COPY agentspaces-typescript /workspace/agentspaces-typescript
# Installed and built in the image, so esbuild and workerd match this image's platform and not the
# machine that checked the sources out.
RUN cd /workspace/agentspaces-typescript && npm ci && npm run build && npm run build:packages
COPY agentspaces-example-apps/browser-council /workspace/examples/browser-council
RUN cd /workspace/examples/browser-council && node tools/build.mjs

# The gallery: nginx over the pages the node stage bundled (site/dist) and docker/gallery.conf.
FROM nginx:1.27-alpine AS gallery
COPY --from=node /workspace/examples/browser-council/site /usr/share/nginx/html
COPY agentspaces-example-apps/browser-council/docker/gallery.conf /etc/nginx/conf.d/default.conf
