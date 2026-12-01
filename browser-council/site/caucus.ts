/**
 * The caucus room: two citizen senators, each a page, open a direct `webrtc` channel through the
 * Speaker's RELAY seed and pass whip notes over it. The signals cross the relay; the notes do
 * not. `window.caucus` carries the result and `window.sendNotes(n)` (the dialer) sends n notes
 * and waits for their echoes, so the driver can count the seed's relay counters before and
 * after. Follows packages/webrtc/test/two-browser-page.ts.
 *
 * The pages gather ICE candidates through the STUN and TURN servers they are given, from page
 * parameters or from the `iceServers` of /config.json (the Compose gallery serves its coturn
 * there); with neither, as in the in-process demo and the fleet test, they use host candidates
 * only. See `iceServers` below.
 */

import { Identity, Peer, groupIdFromFounding, parseSeed } from "@agentspaces/client";
import type { FrameChannel } from "@agentspaces/client";
import { WebRtcBinding } from "@agentspaces/webrtc";
import type { WebRtcOptions } from "@agentspaces/webrtc";

type IceServer = NonNullable<WebRtcOptions["iceServers"]>[number];

declare global {
  interface Window {
    caucus: { ok: boolean; role: string; peerId: string; reason?: string; received: string[]; sent: number; open: boolean;
      iceUrls: string[] };
    sendNotes: (count: number) => Promise<{ sent: number; echoed: number }>;
  }
}

const sleep = (ms: number) => new Promise((r) => setTimeout(r, ms));
const encoder = new TextEncoder();
const decoder = new TextDecoder();

function text(id: string, value: string): void {
  const node = document.getElementById(id);
  if (node !== null) {
    node.textContent = value;
  }
}

/**
 * The STUN and TURN servers of this page. Page parameters win: `stun=stun:host:3478` (repeatable) and
 * `turn=turn:host:3478` (repeatable) with `turnUser` and `turnCredential` for the TURN servers. Otherwise the
 * `iceServers` of /config.json, in the shape of an RTCIceServer, which the Compose gallery serves for its coturn
 * container. With neither, the list is empty and the pages connect by host candidates, as in the in-process demo.
 */
function iceServers(params: URLSearchParams, configured: IceServer[] | undefined): IceServer[] {
  const servers: IceServer[] = params.getAll("stun").map((urls) => ({ urls }));
  const turn = params.getAll("turn");
  if (turn.length > 0) {
    servers.push({ urls: turn, username: params.get("turnUser") ?? "", credential: params.get("turnCredential") ?? "" });
  }
  return servers.length > 0 ? servers : configured ?? [];
}

async function run(): Promise<void> {
  const params = new URLSearchParams(location.search);
  const config = await fetch("/config.json").then((r) => r.json()) as { seed: string; invite: string; iceServers?: IceServer[] };
  const role = params.get("role") ?? "acceptor";
  const seed = params.get("seed") ?? config.seed;
  const invite = params.get("invite") ?? config.invite;
  const maxSeconds = Number(params.get("maxSeconds") ?? 90);
  const peer = new Peer(Identity.generate(), groupIdFromFounding(invite));
  const ice = iceServers(params, config.iceServers);
  window.caucus = { ok: false, role, peerId: peer.identity.peerId, received: [], sent: 0, open: false,
    iceUrls: ice.flatMap((server) => server.urls) };
  text("role", role);
  if (ice.length > 0) {
    text("ice", window.caucus.iceUrls.join(", "));
  }
  let inbound: FrameChannel | null = null;
  const binding = await WebRtcBinding.install(peer, { iceServers: ice }, (channel) => { inbound = channel; });
  await peer.connectAny([parseSeed(seed, 7500, null)]);
  text("status", `joined over ${peer.currentChannel()?.scheme} as ${peer.identity.peerId.slice(0, 10)}…`);
  const deadline = Date.now() + maxSeconds * 1000;

  if (role === "acceptor") {
    while (inbound === null && Date.now() < deadline) {
      await sleep(100);
    }
    if (inbound === null) {
      window.caucus.reason = "no inbound channel";
      return;
    }
    const channel = inbound as FrameChannel;
    channel.onFrame((frame) => {
      const note = decoder.decode(frame);
      window.caucus.received.push(note);
      channel.send(encoder.encode("received: " + note));
      window.caucus.sent += 1;
      text("notes", String(window.caucus.received.length) + " whip notes received");
    });
    window.caucus.open = true;
    window.caucus.ok = true;
    text("status", "caucus open: direct channel from the other citizen");
    return;
  }

  let target: string | null = null;
  while (target === null && Date.now() < deadline) {
    for (const [id, ad] of peer.members) {
      const endpoints = (ad["endpoints"] as { transport?: unknown }[] | undefined) ?? [];
      if (id !== peer.identity.peerId && endpoints.some((e) => e.transport === "webrtc")) {
        target = id;
        break;
      }
    }
    if (target === null) {
      await sleep(100);
    }
  }
  if (target === null) {
    window.caucus.reason = "the other citizen never appeared";
    return;
  }
  const channel = await binding.connect(target);
  const echoes: string[] = [];
  channel.onFrame((frame) => {
    echoes.push(decoder.decode(frame));
    window.caucus.received.push(echoes[echoes.length - 1]!);
  });
  window.sendNotes = async (count: number) => {
    const before = echoes.length;
    for (let i = 0; i < count; i++) {
      channel.send(encoder.encode(`whip note ${window.caucus.sent + 1}: hold the line on the snack budget`));
      window.caucus.sent += 1;
    }
    const until = Date.now() + 15_000;
    while (echoes.length < before + count && Date.now() < until) {
      await sleep(50);
    }
    text("notes", `${window.caucus.sent} whip notes sent, ${echoes.length} echoed`);
    return { sent: count, echoed: echoes.length - before };
  };
  const first = await window.sendNotes(1);
  window.caucus.open = true;
  window.caucus.ok = first.echoed === 1;
  text("status", window.caucus.ok ? "caucus open: direct channel to the other citizen" : "the first note was not echoed");
}

run().catch((e) => {
  if (window.caucus === undefined) {
    window.caucus = { ok: false, role: "?", peerId: "?", received: [], sent: 0, open: false, iceUrls: [] };
  }
  window.caucus.reason = e instanceof Error ? e.message : String(e);
  text("status", "caucus failed: " + window.caucus.reason);
});
