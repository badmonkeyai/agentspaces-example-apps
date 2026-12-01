/**
 * Bundles the gallery page, the resident tab's page and worker, the caucus page, and the Archive
 * Worker with esbuild, from the already built @agentspaces packages (tools/paths.mjs). Output:
 * site/dist/*.js and archive/dist/*.mjs. Run `npm run build` here; the Java fleet test runs it too.
 */

import { mkdirSync } from "node:fs";
import { join } from "node:path";
import { EXAMPLE, PACKAGES, TS_ROOT, missing, tool } from "./paths.mjs";

const absent = missing();
if (absent !== null) {
  console.error(absent);
  process.exit(2);
}
const esbuild = tool("esbuild");
mkdirSync(join(EXAMPLE, "site", "dist"), { recursive: true });
mkdirSync(join(EXAMPLE, "archive", "dist"), { recursive: true });

const common = {
  bundle: true,
  format: "esm",
  target: "es2022",
  alias: PACKAGES,
  nodePaths: [join(TS_ROOT, "node_modules"), join(EXAMPLE, "node_modules")],
  logLevel: "warning",
  legalComments: "none",
};

await esbuild.build({
  ...common,
  platform: "browser",
  entryPoints: {
    gallery: join(EXAMPLE, "site", "gallery.ts"),
    "resident-page": join(EXAMPLE, "site", "resident-page.ts"),
    "resident-worker": join(EXAMPLE, "site", "resident-worker.ts"),
    caucus: join(EXAMPLE, "site", "caucus.ts"),
    council: join(EXAMPLE, "site", "council.ts"),
  },
  outdir: join(EXAMPLE, "site", "dist"),
  external: ["node-datachannel", "node-datachannel/polyfill"],
});

await esbuild.build({
  ...common,
  platform: "neutral",
  mainFields: ["module", "main"],
  entryPoints: {
    worker: join(EXAMPLE, "archive", "src", "index.ts"),
    "precedents-kv": join(EXAMPLE, "archive", "src", "precedents-kv.ts"),
  },
  outdir: join(EXAMPLE, "archive", "dist"),
  outExtension: { ".js": ".mjs" },
  external: ["cloudflare:workers"],
});
console.log("built site/dist and archive/dist");
