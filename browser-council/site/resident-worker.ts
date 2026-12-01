/**
 * The resident tab's worker: the Citizen's seat. A custom worker script (the package README's
 * "custom worker" path): it starts a `ResidentHost` the way `@agentspaces/browser/worker` does,
 * seeds the host's identity from the key the gallery serves (so the fleet's vote grant can name
 * the Citizen's PeerId before the tab exists; the demo launcher serves that key to loopback requests
 * only, and a deployment would not), and binds the Citizen, a decorated agent whose
 * `@ballot` runs here in the worker. The Citizen's vote is cast from the browser, signed by the
 * Citizen's own agent key, and counted as its own voter.
 */

import { ResidentHost, IndexedDbKeyStore, PEER_KEY, PEER_PUB, databaseName } from "@agentspaces/browser";
import type { PortLike } from "@agentspaces/browser";
import { agent, ballot, bytes, groupIdFromFounding } from "@agentspaces/client";
import type { Proposal } from "@agentspaces/client";
import { FloorSpeech } from "./council.js";

interface SharedScope { onconnect: ((event: { ports: PortLike[] }) => void) | null }
interface DedicatedScope extends PortLike { close(): void }

const PREFIX = "motion:";
let floor: { write(value: object, lease: string): string } | null = null;

/** The Citizen: for the people, for snacks, for cats, and against the rest. */
@agent("citizen", { description: "The Citizen's seat: votes from a resident browser tab" })
class Citizen {
  cast = 0;

  @ballot("votes", { prefix: PREFIX, lease: "12h" })
  vote(proposal: Proposal): string | null {
    const motionId = proposal.proposalId.slice(PREFIX.length);
    const q = proposal.question.toLowerCase();
    const aye = ["people", "snack", "cat", "weather", "pizza", "friday", "coffee", "nebraska", "pun"].some((word) => q.includes(word));
    const line = aye ? "From the gallery: this is the kind of thing a citizen can get behind."
      : "From the gallery: with respect, the people did not ask for this.";
    this.cast += 1;
    floor?.write(new FloorSpeech(motionId, "The Citizen", line, aye ? "aye" : "nay"), "12h");
    return aye ? "aye" : "nay";
  }
}

async function seedIdentity(): Promise<void> {
  const params = new URL(self.location.href).searchParams;
  const invite = params.get("invite");
  const key = params.get("key");
  const pub = params.get("pub");
  if (invite === null || key === null || pub === null) {
    return;                                            // no key given: the host mints its own identity
  }
  const database = databaseName(groupIdFromFounding(invite));
  const keys = new IndexedDbKeyStore(database);
  if ((await keys.load(PEER_KEY)) === null) {
    await keys.save(PEER_KEY, bytes.fromHex(key));
    await keys.save(PEER_PUB, bytes.fromHex(pub));
  }
}

function start(): ResidentHost {
  const scope = globalThis as unknown as SharedScope & DedicatedScope;
  const shared = "onconnect" in scope
    && typeof (globalThis as { SharedWorkerGlobalScope?: unknown }).SharedWorkerGlobalScope === "function";
  const host = new ResidentHost({ shared });
  const citizen = new Citizen();
  host.onResume(() => {
    // Bound again on every resume: the host closes its bindings on pause (JS-R-03).
    host.bind(citizen);
    const binder = host.binder();
    floor = binder.space("floor");
    for (const name of ["votes", "floor"]) {
      host.peer?.pullSpace(name);
    }
  });
  setInterval(() => { host.peer?.pullSpace("votes"); }, 1500);
  const seeded = seedIdentity();
  const attach = (port: PortLike): void => { void seeded.then(() => host.attach(port)); };
  if (shared) {
    scope.onconnect = (event) => {
      for (const port of event.ports) {
        attach(port);
      }
    };
  } else {
    const port: PortLike = {
      postMessage: (message) => scope.postMessage(message),
      get onmessage() { return scope.onmessage; },
      set onmessage(handler) { scope.onmessage = handler; },
      close: () => { void host.stop().finally(() => { globalThis.setTimeout(() => scope.close(), 250); }); },
    };
    attach(port);
  }
  return host;
}

export const host = start();
