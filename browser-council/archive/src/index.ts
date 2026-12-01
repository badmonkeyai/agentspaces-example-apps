/**
 * The Archive: a connector cell on workerd (and, unchanged, on celld or Cloudflare) publishing
 * two assets to the committee's fleet as AssetCards:
 *
 * - `workers://archive/do/Hansard`, a Durable Object holding the roll of decisions in its own
 *   SQLite, with one read (`getRoll`) and one operation (`recordDecision`) wrapped in `once`, so
 *   a retry under the same invocation id, forced or not, records a decision once;
 * - `workers://archive/kv/PRECEDENTS`, a KV table of the committee's precedents by topic, read
 *   through the data-query capability (`op: get, key: precedent/<topic>`).
 *
 * The Java Parliamentarian reads a precedent and records each minute through these. The same
 * bundle and `wrangler.json` deploy to Cloudflare; `tools/run-archive.mjs` runs it on workerd.
 */

import { DurableObject } from "cloudflare:workers";
import { AgentSpacesConnectorCell, once } from "@agentspaces/workers";
import type { AssetManifest, CellEnv } from "@agentspaces/workers";

export interface Env extends CellEnv {
  HANSARD: DurableObjectNamespace<Hansard>;
  FLEET: DurableObjectNamespace<Fleet>;
  PRECEDENTS: KVNamespace;
  AGENTSPACES_GROUP: string;
  AGENTSPACES_SEEDS: string;
  AGENTSPACES_INVITE: string;
  AGENTSPACES_PROFILE: string;
}

/** The roll of decisions; every operation body runs once per invocation id. */
export class Hansard extends DurableObject<Env> {
  private runs = 0;

  constructor(ctx: DurableObjectState, env: Env) {
    super(ctx, env);
    ctx.storage.sql.exec("CREATE TABLE IF NOT EXISTS roll (seq INTEGER PRIMARY KEY AUTOINCREMENT, motionId TEXT UNIQUE NOT NULL,"
      + " title TEXT NOT NULL, winner TEXT NOT NULL, tally TEXT NOT NULL, precedent TEXT NOT NULL, recordedAt TEXT NOT NULL)");
    ctx.storage.sql.exec("CREATE TABLE IF NOT EXISTS counters (name TEXT PRIMARY KEY, n INTEGER NOT NULL)");
  }

  /** The read operation: the roll in sequence order. */
  async getRoll(_params: Record<string, string> = {}): Promise<Record<string, string>[]> {
    return this.ctx.storage.sql.exec<{ seq: number; motionId: string; title: string; winner: string; tally: string; precedent: string }>(
      "SELECT seq, motionId, title, winner, tally, precedent FROM roll ORDER BY seq").toArray()
      .map((row) => ({ seq: String(row.seq), motionId: row.motionId, title: row.title, winner: row.winner, tally: row.tally,
        precedent: row.precedent }));
  }

  /** The operation under a forced retry: the body runs once per invocation id. */
  async recordDecision(params: { motionId: string; title: string; winner: string; tally: string; precedent?: string },
                       invocationId: string): Promise<Record<string, string>> {
    return once(this.ctx.storage, invocationId, () => this.record(params));
  }

  /** How many operation bodies ran, in memory and across this object's SQLite: the proof of exactly once. */
  async runCount(): Promise<{ inMemory: number; durable: number; recorded: number }> {
    const sql = this.ctx.storage.sql;
    const runs = sql.exec<{ n: number }>("SELECT n FROM counters WHERE name = 'runs'").toArray()[0];
    const recorded = sql.exec<{ c: number }>("SELECT COUNT(*) AS c FROM roll").toArray()[0];
    return { inMemory: this.runs, durable: Number(runs?.n ?? 0), recorded: Number(recorded?.c ?? 0) };
  }

  private record(params: { motionId: string; title: string; winner: string; tally: string; precedent?: string }): Record<string, string> {
    const sql = this.ctx.storage.sql;
    sql.exec("INSERT OR IGNORE INTO roll (motionId, title, winner, tally, precedent, recordedAt) VALUES (?, ?, ?, ?, ?, ?)",
      params.motionId, params.title, params.winner, params.tally, params.precedent ?? "", new Date().toISOString());
    sql.exec("INSERT INTO counters (name, n) VALUES ('runs', 1) ON CONFLICT(name) DO UPDATE SET n = n + 1");
    this.runs += 1;
    const row = sql.exec<{ seq: number }>("SELECT seq FROM roll WHERE motionId = ?", params.motionId).toArray()[0]!;
    return { seq: String(row.seq), motionId: params.motionId, winner: params.winner };
  }
}

/** The connector cell: one per deployment, named `connector`, publishing the Hansard and the precedents. */
export class Fleet extends AgentSpacesConnectorCell<Env> {
  protected manifest(_env: Env): AssetManifest {
    return {
      application: "archive",
      runtime: "workerd",
      freshness: "PT30S",
      durableObjects: [{
        binding: "HANSARD", className: "Hansard", shape: "aspace:HansardRoll",
        description: "The roll of the committee's decisions",
        read: [{ name: "getRoll", params: [], description: "the roll in sequence order",
          resultShape: "seq,motionId,title,winner,tally,precedent" }],
        invoke: [{ name: "recordDecision", params: ["motionId", "title", "winner", "tally", "precedent"],
          description: "record a decision in the roll, once per invocation" }],
        objects: ["hansard"],
      }],
      kv: [{
        binding: "PRECEDENTS", description: "The committee's precedents by topic", shape: "aspace:Precedent",
        prefixes: ["precedent/"],
      }],
    };
  }
}

/**
 * The Worker: `/wake`, `/status`, and `/pause` reach the connector cell (the cron wakes it each
 * minute on Cloudflare); `/runs` and `/roll` read the Hansard for the demonstration's proof.
 */
export default {
  async fetch(request: Request, env: Env): Promise<Response> {
    const url = new URL(request.url);
    if (url.pathname === "/runs") {
      return Response.json(await env.HANSARD.getByName("hansard").runCount());
    }
    if (url.pathname === "/roll") {
      return Response.json(await env.HANSARD.getByName("hansard").getRoll());
    }
    if (url.pathname === "/precedent") {
      const key = url.searchParams.get("key") ?? "precedent/general";
      return Response.json({ key, value: await env.PRECEDENTS.get(key, "text") });
    }
    if (url.pathname === "/precedents") {
      const page = await env.PRECEDENTS.list({ prefix: url.searchParams.get("prefix") ?? "precedent/" });
      return Response.json({ keys: page.keys.map((k) => k.name), complete: page.list_complete });
    }
    return env.FLEET.getByName("connector").fetch(request);
  },
  scheduled(_event: unknown, env: Env): Promise<Response> {
    return env.FLEET.getByName("connector").fetch("https://cell/wake");
  },
};
