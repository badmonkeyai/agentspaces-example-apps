/**
 * Where the already built TypeScript workspace is, and how to load its tools from here. The
 * example resolves @agentspaces/* and the dev tools (esbuild, playwright, workerd) from its own
 * node_modules when `npm install` has been run, and otherwise from the workspace two
 * directories up, so a checkout with the workspace built needs no install step here.
 */

import { createRequire } from "node:module";
import { existsSync } from "node:fs";
import { dirname, join, resolve } from "node:path";
import { fileURLToPath, pathToFileURL } from "node:url";

export const EXAMPLE = resolve(dirname(fileURLToPath(import.meta.url)), "..");
export const TS_ROOT = resolve(EXAMPLE, "..", "..", "agentspaces-typescript");

/** The @agentspaces packages: the workspace's built outputs. */
export const PACKAGES = {
  "@agentspaces/client": join(TS_ROOT, "build", "src", "index.js"),
  "@agentspaces/client/node": join(TS_ROOT, "build", "src", "node", "index.js"),
  "@agentspaces/browser": join(TS_ROOT, "packages", "browser", "build", "src", "index.js"),
  "@agentspaces/browser/worker": join(TS_ROOT, "packages", "browser", "build", "src", "worker.js"),
  "@agentspaces/webrtc": join(TS_ROOT, "packages", "webrtc", "build", "src", "index.js"),
  "@agentspaces/workers": join(TS_ROOT, "packages", "workers", "build", "src", "index.js"),
  "@agentspaces/connect": join(TS_ROOT, "packages", "connect", "build", "src", "index.js"),
  "@agentspaces/node": join(TS_ROOT, "packages", "node", "build", "src", "index.js"),
  "@agentspaces/ordered": join(TS_ROOT, "packages", "ordered", "build", "src", "index.js"),
};

/** The first of the example's and the workspace's node_modules that holds a package. */
function nodeModulesFor(name) {
  for (const root of [EXAMPLE, TS_ROOT]) {
    if (existsSync(join(root, "node_modules", name))) {
      return join(root, "node_modules");
    }
  }
  return null;
}

/** Loads a CommonJS dev tool (esbuild, playwright) from whichever node_modules has it. */
export function tool(name) {
  const modules = nodeModulesFor(name);
  if (modules === null) {
    throw new Error(`${name} is not installed in ${EXAMPLE} or ${TS_ROOT}; run npm install in agentspaces-typescript`);
  }
  return createRequire(join(modules, "x.js"))(name);
}

/** Loads an ES module dev tool by path from whichever node_modules has it. */
export async function toolModule(name) {
  const modules = nodeModulesFor(name);
  if (modules === null) {
    throw new Error(`${name} is not installed in ${EXAMPLE} or ${TS_ROOT}`);
  }
  const pkg = JSON.parse((await import("node:fs")).readFileSync(join(modules, name, "package.json"), "utf-8"));
  const entry = typeof pkg.exports === "string" ? pkg.exports : pkg.exports?.["."]?.import ?? pkg.exports?.["."]?.default ?? pkg.main;
  return import(pathToFileURL(join(modules, name, entry)).href);
}

/** The path of a binary under .bin, or null. */
export function binary(name) {
  for (const root of [EXAMPLE, TS_ROOT]) {
    const path = join(root, "node_modules", ".bin", name);
    if (existsSync(path)) {
      return path;
    }
  }
  return null;
}

/** What is missing for the pages and the Archive to build and run; null when everything is present. */
export function missing() {
  for (const [name, path] of Object.entries(PACKAGES)) {
    if (!existsSync(path)) {
      return `${name} is not built (${path})`;
    }
  }
  for (const name of ["esbuild", "playwright"]) {
    if (nodeModulesFor(name) === null) {
      return `${name} is not installed`;
    }
  }
  return null;
}
