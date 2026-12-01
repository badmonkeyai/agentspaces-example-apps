/**
 * The resident tab's page: connects to the Citizen's worker (`@agentspaces/browser`'s `connect`),
 * shows the host's state, and lists the Citizen's own floor lines as they are written from the
 * worker. `window.resident` carries the page's state for the headless driver.
 */

import { connect } from "@agentspaces/browser";
import type { BrowserHost } from "@agentspaces/browser";
import { Template } from "@agentspaces/client";
import { FloorSpeech } from "./council.js";

declare global {
  interface Window {
    resident: { peerId: string | null; shared: boolean | null; state: unknown; votes: { motionId: string; vote: string }[];
      error: string | null };
  }
}

const votes: { motionId: string; vote: string }[] = [];
window.resident = { peerId: null, shared: null, state: null, votes, error: null };

function text(id: string, value: string): void {
  const node = document.getElementById(id);
  if (node !== null) {
    node.textContent = value;
  }
}

async function main(): Promise<void> {
  const config = await fetch("/config.json").then((r) => r.json()) as { seed: string; invite: string };
  // Demo only: the in-process launcher serves the Citizen's private key here, to loopback requests, so the worker can seed
  // its identity before the fleet's vote grant is read. A deployment takes the identity from the tab and the grant from the operator.
  const citizen = await fetch("/citizen-key.json").then((r) => r.json()) as { key: string; pub: string; peerId: string };
  const params = new URLSearchParams(location.search);
  const seed = params.get("seed") ?? config.seed;
  const invite = params.get("invite") ?? config.invite;
  const worker = `/dist/resident-worker.js?${new URLSearchParams({ invite, key: citizen.key, pub: citizen.pub })}`;
  const host: BrowserHost = await connect({ founding: invite, seeds: [seed], worker, agentName: "citizen", tickMillis: 500 });
  window.resident.peerId = host.peerId;
  window.resident.shared = host.shared;
  text("status", `seated as ${host.peerId.slice(0, 10)}… (${host.shared ? "shared" : "dedicated"} worker) over ${seed}`);
  host.on("state", (s: { paused: boolean; connected: boolean; residency?: string }) => {
    window.resident.state = s;
    text("state", `${s.paused ? "paused" : "running"}, ${s.connected ? "connected" : "offline"}, ${s.residency ?? "resident"}`);
  });
  const list = document.getElementById("votes")!;
  host.space("floor").watch(new Template(FloorSpeech, { senator: "The Citizen" }), (event: { kind: string; entry: { value: FloorSpeech } }) => {
    if (event.kind === "WRITTEN") {
      const speech = event.entry.value;
      votes.push({ motionId: speech.motionId, vote: speech.vote });
      const item = document.createElement("li");
      item.textContent = `${speech.motionId}: ${speech.vote}. ${speech.text}`;
      list.append(item);
    }
  });
}

main().catch((e) => {
  window.resident.error = e instanceof Error ? e.message : String(e);
  text("status", "could not take the seat: " + window.resident.error);
});
