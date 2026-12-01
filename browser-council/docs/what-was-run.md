# What was and was not run

Written for: reviewers deciding how far to trust each part of the example.

- Run (2026-11-04, AgentSpaces 0.5.0): the fleet test in [Requirements and the tests that prove them](requirements.md), green five times, with the timings quoted (it runs
  `node tools/build.mjs`), and eleven more green runs of a copy of it that also prints what each seat committed (the
  copy stays outside this directory); `mvn -q -o compile exec:java` for the interactive demo, which tabled, minuted,
  and archived all ten motions; and a headless Chromium on the demo's gallery, which showed fourteen floor lines on
  every motion card with the Speaker's two among them, showed `/citizen-key.json` answering 200 to requests for
  `127.0.0.1` and `localhost` and 403 to a request with another `Host` header, and showed the caucus pages handing the
  `stun=` and `turn=` parameters to `RTCPeerConnection` and handing it no servers without them. Run when the
  example was written (2026-10-18): the type check of `site/` and `archive/src` with the workspace's `tsc`; re-run for
  `site/` on 2026-11-04 with no errors (this workspace lacks the Cloudflare type declarations `archive/src` needs).
- Not run: `compose.yaml` and the Dockerfiles (no Docker in this workspace). They were read against one another
  and against the in-process launcher: the Node Dockerfile copies only paths inside the build context that
  `compose.yaml` gives it (the workspace root), its in-image paths match the commands in `compose.yaml` and the
  sibling layout `tools/paths.mjs` expects, its ignore file has the `<Dockerfile>.dockerignore` name that BuildKit
  reads beside the Dockerfile, and `docker/java.Dockerfile` copies only paths inside its own context. A first
  `docker compose build` can still show something only Docker shows. Also not run: `wrangler deploy` of
  `archive/wrangler.json` (no Cloudflare account); the Claude Haiku path (no key in this workspace; the wiring is
  the one `agentspaces-springai`'s `FleetModelSpringBootTest` and the jev example prove, switched by the
  `haiku-live` profile).
- celld: the Archive bundle uses only the APIs celld supports
  (Durable Objects, SQLite, alarms, outbound WebSocket). No celld binary is installed here, so
  workerd is the run; the documented path is the same `archive/dist/worker.mjs` under a celld
  configuration with the four `vars`, as `packages/workers/README.md` describes.
