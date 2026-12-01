/**
 * Runs the Archive under workerd for the fleet test and the demo (the pattern of
 * packages/workers/test/workers/workerd-run.ts): a workerd config with the Hansard and Fleet
 * namespaces on SQLite under `dataDir`, the precedents KV service, and the `vars` as text
 * bindings; then `/wake` and one JSON line per event on stdout: `up` with the cell's PeerID,
 * `runs` whenever the Hansard's run counter moves, `done` on `stop` from stdin, SIGTERM, or
 * after `maxSeconds`.
 *
 *   node tools/run-archive.mjs <groupId> <seed-url> [dataDir] [maxSeconds] [port]
 */

import { spawn } from "node:child_process";
import { copyFileSync, existsSync, mkdirSync, mkdtempSync, writeFileSync } from "node:fs";
import { createServer } from "node:net";
import { tmpdir } from "node:os";
import { join } from "node:path";
import { createInterface } from "node:readline";
import { EXAMPLE, binary } from "./paths.mjs";

const sleep = (millis) => new Promise((resolve) => setTimeout(resolve, millis));

function freePort() {
  return new Promise((ok) => {
    const server = createServer();
    server.listen(0, "127.0.0.1", () => {
      const port = server.address().port;
      server.close(() => ok(port));
    });
  });
}

async function main() {
  const [group, seeds, dataDirArg, maxSeconds, portArg] = process.argv.slice(2);
  const workerd = binary("workerd");
  if (workerd === null) {
    console.log(JSON.stringify({ event: "error", reason: "workerd is not installed (npm install --save-dev workerd in agentspaces-typescript)" }));
    return 2;
  }
  const bundle = join(EXAMPLE, "archive", "dist", "worker.mjs");
  const kv = join(EXAMPLE, "archive", "dist", "precedents-kv.mjs");
  if (!existsSync(bundle) || !existsSync(kv)) {
    console.log(JSON.stringify({ event: "error", reason: "archive/dist is not built; run node tools/build.mjs" }));
    return 2;
  }
  const dir = dataDirArg ?? mkdtempSync(join(tmpdir(), "aspace-archive-"));
  mkdirSync(join(dir, "data"), { recursive: true });
  // workerd resolves `embed` relative to the config file, so the bundles sit beside it.
  copyFileSync(bundle, join(dir, "worker.mjs"));
  copyFileSync(kv, join(dir, "precedents-kv.mjs"));
  const port = portArg !== undefined ? Number(portArg) : await freePort();
  const text = (name, value) => `(name = "${name}", text = "${value.replace(/"/g, "\\\"")}")`;
  writeFileSync(join(dir, "config.capnp"), `using Workerd = import "/workerd/workerd.capnp";
const config :Workerd.Config = (
  services = [
    (name = "main", worker = (
      modules = [(name = "worker.mjs", esModule = embed "worker.mjs")],
      compatibilityDate = "2026-10-01",
      durableObjectNamespaces = [
        (className = "Hansard", uniqueKey = "hansard-v1", enableSql = true),
        (className = "Fleet", uniqueKey = "fleet-v1", enableSql = true)
      ],
      durableObjectStorage = (localDisk = "disk"),
      bindings = [
        (name = "HANSARD", durableObjectNamespace = "Hansard"),
        (name = "FLEET", durableObjectNamespace = "Fleet"),
        (name = "PRECEDENTS", kvNamespace = "precedents"),
        ${text("AGENTSPACES_GROUP", group)},
        ${text("AGENTSPACES_SEEDS", seeds)},
        ${text("AGENTSPACES_INVITE", "")},
        ${text("AGENTSPACES_PROFILE", "dev-local")}
      ])),
    (name = "precedents", worker = (
      modules = [(name = "precedents-kv.mjs", esModule = embed "precedents-kv.mjs")],
      compatibilityDate = "2026-10-01")),
    (name = "internet", network = (allow = ["private", "public"])),
    (name = "disk", disk = (path = "data", writable = true))
  ],
  sockets = [(name = "http", address = "127.0.0.1:${port}", http = (), service = "main")],
);
`);
  const server = spawn(workerd, ["serve", join(dir, "config.capnp")], { cwd: dir });
  let output = "";
  server.stdout?.on("data", (d) => { output += d; });
  server.stderr?.on("data", (d) => { output += d; });
  const get = async (path) => {
    const response = await fetch(`http://127.0.0.1:${port}${path}`);
    const body = await response.text();
    try {
      return JSON.parse(body);
    } catch {
      throw new Error(`GET ${path} answered ${response.status}: ${body.slice(0, 300)}`);
    }
  };
  const stopServer = () => new Promise((done) => {
    if (server.exitCode !== null) {
      done();
      return;
    }
    server.once("exit", () => done());
    server.kill();
  });
  try {
    let up = false;
    for (let attempt = 0; attempt < 150 && !up; attempt++) {
      try {
        await get("/status");
        up = true;
      } catch {
        await sleep(200);
      }
    }
    if (!up) {
      console.log(JSON.stringify({ event: "error", reason: `workerd did not answer on ${port}: ${output}` }));
      return 1;
    }
    let status = await get("/wake");
    for (let attempt = 0; attempt < 50 && status["connected"] !== true; attempt++) {
      await sleep(300);
      status = await get("/status");
    }
    console.log(JSON.stringify({ event: "up", peerId: status["peerId"], connected: status["connected"], port, dir,
      assets: status["assets"] }));
    let stopping = false;
    const stop = () => { stopping = true; };
    process.on("SIGTERM", stop);
    process.on("SIGINT", stop);
    createInterface({ input: process.stdin }).on("line", (line) => { if (line.trim() === "stop") { stop(); } }).on("close", stop);
    const deadline = Date.now() + Number(maxSeconds ?? 600) * 1000;
    let last = "";
    while (!stopping && Date.now() < deadline) {
      try {
        const runs = JSON.stringify({ event: "runs", ...(await get("/runs")) });
        if (runs !== last) {
          console.log(runs);
          last = runs;
        }
      } catch (e) {
        console.log(JSON.stringify({ event: "log", line: String(e instanceof Error ? e.message : e) }));
      }
      await sleep(250);
    }
    const runs = await get("/runs");
    console.log(JSON.stringify({ event: "done", ...runs }));
    return 0;
  } finally {
    await stopServer();
    for (const line of output.split("\n")) {
      if (line.trim().length > 0) {
        console.log(JSON.stringify({ event: "log", line }));
      }
    }
  }
}

main().then((code) => process.exit(code), (e) => {
  console.log(JSON.stringify({ event: "error", reason: String(e instanceof Error ? e.message : e) }));
  process.exit(1);
});
