/**
 * The one import and the one call of JS-Q-USA-01: a web developer joins the committee's fleet
 * from a page with `joinCouncil({ seed, invite })`, given the gallery's seed URL and the invite
 * code (the group's founding), and gets back the peer and space handles. Everything else on the
 * gallery is rendering.
 */

import { Identity, Peer, Space, Template, entry, groupIdFromFounding, parseSeed } from "@agentspaces/client";
import type { Entry, SpaceEvent } from "@agentspaces/client";

/** The committee's records, by the Java schema names the fleet writes them under. */
const PKG = "ai.badmonkey.agentspaces.examples.council.Council$";

@entry(PKG + "Motion#v1")
export class Motion {
  constructor(public motionId = "", public title = "", public text = "", public sponsor = "") {}
}

@entry(PKG + "FloorSpeech#v1")
export class FloorSpeech {
  constructor(public motionId = "", public senator = "", public text = "", public vote = "") {}
}

@entry(PKG + "Verdict#v1")
export class Verdict {
  constructor(public motionId = "", public title = "", public winner = "", public tally = "") {}
}

@entry(PKG + "Minute#v1")
export class Minute {
  constructor(public motionId = "", public title = "", public winner = "", public tally = "", public clerk = "",
              public commitIndex = 0) {}
}

@entry(PKG + "ArchiveReceipt#v1")
export class ArchiveReceipt {
  constructor(public motionId = "", public invocationId = "", public precedent = "", public hansardSeq = "",
              public archivedBy = "") {}
}

export type CouncilOptions = {
  /** The seed to dial, as `wss://host:port/aspace` (or `ws://` in development). */
  seed: string;
  /** The invite code: the group's founding. */
  invite: string;
};

/** A joined visitor: the peer and the committee's spaces, pulled on a short cadence. */
export class CouncilVisitor {
  private readonly spaces = new Map<string, Space>();
  private readonly timer: ReturnType<typeof setInterval>;

  constructor(readonly peer: Peer, readonly options: CouncilOptions) {
    this.timer = setInterval(() => {
      for (const name of this.spaces.keys()) {
        peer.pullSpace(name);
      }
    }, 1000);
  }

  /** A space handle, its stream pulled from the seed. */
  space(name: string): Space {
    let space = this.spaces.get(name);
    if (space === undefined) {
      space = new Space(this.peer, name);
      this.spaces.set(name, space);
      this.peer.pullSpace(name);
    }
    return space;
  }

  /** Watches a record type in a space: every live entry now, then each event. */
  watch<T>(name: string, type: new (...args: never[]) => T, listener: (entry: Entry<T>, event: SpaceEvent<T>["kind"] | "LIVE") => void): void {
    const space = this.space(name);
    const template = new Template(type as unknown as new () => T);
    for (const found of space.entries(template, 10_000)) {
      listener(found, "LIVE");
    }
    space.watch(template, (event) => listener(event.entry, event.kind));
  }

  /** What the page is connected over, for the record. */
  status(): { peerId: string; scheme: string | null; sessionFramesSent: number; members: number; connected: boolean } {
    return { peerId: this.peer.identity.peerId, scheme: this.peer.currentChannel()?.scheme ?? null,
      sessionFramesSent: this.peer.sessionFramesSent, members: this.peer.members.size, connected: this.peer.connected() };
  }

  close(): void {
    clearInterval(this.timer);
    this.peer.close();
  }
}

/**
 * Joins the committee as a visitor: one call. The identity is minted for this visit; a
 * visitor reads and watches, and that is all the gallery needs.
 */
export async function joinCouncil(options: CouncilOptions): Promise<CouncilVisitor> {
  const peer = new Peer(Identity.generate(), groupIdFromFounding(options.invite));
  await peer.connectAny([parseSeed(options.seed, 7500, null)]);
  return new CouncilVisitor(peer, options);
}
