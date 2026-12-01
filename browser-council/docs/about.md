# About the browser council

Written for: anyone new to this example who wants the whole story before reading the code.

The browser council example of AgentSpaces for JavaScript (requirements JS-K-06 and JS-Q-USA-01): a committee
of senators votes on a slate of silly motions over an AgentSpaces fleet whose members run in
two Java peers, a public web page, a resident browser tab, a Node process, and a Durable Object
on workerd, with two more browser pages passing whip notes over a direct WebRTC channel. Every
decision is minuted exactly once through an ordered log whose leader is killed mid-session, and
recorded once in the Archive's Hansard under a retry forced while the recording is in flight.

## Join from a page with one import and one call

JS-Q-USA-01; `site/council.ts`:

```ts
import { joinCouncil } from "./dist/council.js";

const council = await joinCouncil({ seed: "wss://127.0.0.1:7721/aspace", invite: "keeping-it-real-v1" });
council.watch("minutes", Minute, (entry) => console.log(entry.value.title, entry.value.winner));
```

The invite code is the group's founding; the seed is the Speaker's `wss` listener. The gallery
page (`site/gallery.ts`) is that call plus rendering. For a fleet that hands out invite keys
through a social beacon, `Peer.joinInvite(key)` in `@agentspaces/client` takes the key instead of
a seed and a founding; this example keeps the seed explicit so the page needs no beacon.

## Architecture position

An application over Layers 0 to 4 and the JavaScript client: the
Spring Boot starter and `agentspaces-springai` on the Java peers; `@agentspaces/client`,
`@agentspaces/browser`, `@agentspaces/webrtc`, `@agentspaces/workers`, `@agentspaces/node`, and
`@agentspaces/ordered` on the JavaScript side. It is the worked composition of the JavaScript
client's design: [The composition](composition.md) maps each piece to the code that realises it.
The claims flow of example 18 became a vote so the gallery has something to cheer.
