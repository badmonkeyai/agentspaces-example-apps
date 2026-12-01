/**
 * The public gallery: joins over wss as a visitor, watches the motions, the floor, the
 * decisions, and the minutes, and renders a live scoreboard. `window.council` carries the
 * page's state for the headless driver (tools/council-driver.mjs).
 */

import { ArchiveReceipt, FloorSpeech, Minute, Motion, Verdict, joinCouncil } from "./council.js";
import type { CouncilVisitor } from "./council.js";

/** A floor line and when its entry was written (its lease's expiry, which follows the write), for ordering. */
type Line = { speech: FloorSpeech; at: number };

type Row = { motion: Motion | null; speeches: Map<string, Line>; verdict: Verdict | null; minute: Minute | null;
  receipt: ArchiveReceipt | null };

const rows = new Map<string, Row>();
let visitor: CouncilVisitor | null = null;
let error: string | null = null;

declare global {
  interface Window {
    council: {
      status(): unknown;
      rows(): { motionId: string; title: string; speeches: number; winner: string | null; minutedBy: string | null;
        hansardSeq: string | null }[];
      error: string | null;
    };
  }
}

/**
 * One slot per senator and line: a senator who speaks twice on a motion keeps both lines. The Speaker
 * does, once to open the question and once to bring the gavel down.
 */
function lineKey(speech: FloorSpeech): string {
  return `${speech.senator}\u0000${speech.text}`;
}

function row(motionId: string): Row {
  let found = rows.get(motionId);
  if (found === undefined) {
    found = { motion: null, speeches: new Map(), verdict: null, minute: null, receipt: null };
    rows.set(motionId, found);
  }
  return found;
}

function text(id: string, value: string): void {
  const node = document.getElementById(id);
  if (node !== null) {
    node.textContent = value;
  }
}

function render(): void {
  const board = document.getElementById("board");
  if (board === null) {
    return;
  }
  const ordered = [...rows.entries()].sort(([a], [b]) => a.localeCompare(b));
  board.replaceChildren(...ordered.map(([motionId, r]) => {
    const card = document.createElement("article");
    card.className = "motion " + (r.verdict === null ? "open" : r.verdict.winner);
    const title = document.createElement("h2");
    title.textContent = r.motion?.title ?? motionId;
    const state = document.createElement("p");
    state.className = "state";
    state.textContent = r.verdict === null ? "before the committee"
      : `${r.verdict.winner === "aye" ? "Carried" : "Defeated"} (${r.verdict.tally})`
        + (r.minute === null ? ", awaiting the clerks" : `, minuted by ${r.minute.clerk}`)
        + (r.receipt === null ? "" : `, Hansard #${r.receipt.hansardSeq || "?"}: ${r.receipt.precedent}`);
    const floor = document.createElement("ul");
    floor.className = "floor";
    const lines = [...r.speeches.values()].sort((a, b) => a.speech.senator.localeCompare(b.speech.senator) || a.at - b.at);
    for (const { speech } of lines) {
      const line = document.createElement("li");
      line.className = speech.vote || "chair";
      line.textContent = `${speech.senator}: ${speech.text}` + (speech.vote ? ` [${speech.vote}]` : "");
      floor.append(line);
    }
    card.append(title, state, floor);
    return card;
  }));
  const decided = [...rows.values()].filter((r) => r.verdict !== null);
  text("tally", `${decided.filter((r) => r.verdict!.winner === "aye").length} carried, `
    + `${decided.filter((r) => r.verdict!.winner === "nay").length} defeated, `
    + `${rows.size - decided.length} open`);
}

async function main(): Promise<void> {
  const params = new URLSearchParams(location.search);
  const config = await fetch("/config.json").then((r) => r.json()) as { seed: string; invite: string };
  const seed = params.get("seed") ?? config.seed;
  const invite = params.get("invite") ?? config.invite;
  text("seed", seed);
  visitor = await joinCouncil({ seed, invite });
  const status = visitor.status();
  text("status", `joined over ${status.scheme} as ${status.peerId.slice(0, 10)}…`);
  visitor.watch("motions", Motion, (e) => { row(e.value.motionId).motion = e.value; render(); });
  visitor.watch("floor", FloorSpeech, (e) => {
    row(e.value.motionId).speeches.set(lineKey(e.value), { speech: e.value, at: e.expiresAtMillis });
    render();
  });
  visitor.watch("decisions", Verdict, (e, kind) => {
    if (kind !== "EXPIRED") {
      row(e.value.motionId).verdict = e.value;   // the clerks take the verdict away; the gavel stays on the board
      render();
    }
  });
  visitor.watch("minutes", Minute, (e) => {
    const r = row(e.value.motionId);
    r.minute = e.value;
    if (r.verdict === null) {
      r.verdict = new Verdict(e.value.motionId, e.value.title, e.value.winner, e.value.tally);
    }
    render();
  });
  visitor.watch("minutes", ArchiveReceipt, (e) => { row(e.value.motionId).receipt = e.value; render(); });
  setInterval(() => {
    const s = visitor!.status();
    text("status", `${s.connected ? "joined" : "reconnecting"} over ${s.scheme} as ${s.peerId.slice(0, 10)}…, ${s.members} members seen`);
  }, 1000);
}

window.council = {
  status: () => (visitor === null ? null : visitor.status()),
  rows: () => [...rows.entries()].sort(([a], [b]) => a.localeCompare(b)).map(([motionId, r]) => ({
    motionId, title: r.motion?.title ?? "", speeches: r.speeches.size, winner: r.verdict?.winner ?? null,
    minutedBy: r.minute?.clerk ?? null, hansardSeq: r.receipt?.hansardSeq ?? null })),
  get error() { return error; },
};

main().catch((e) => {
  error = e instanceof Error ? e.message : String(e);
  text("status", "could not join: " + error);
});
