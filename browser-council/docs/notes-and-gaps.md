# Notes and gaps found

Written for: developers adapting this example, and anyone chasing the gaps it found in the libraries.

- **Relay counters are per target.** `PeerNode.relayStats(groupId)` counts frames per relayed-to
  member. The Floor peer has no direct link to the browser pages, so its membership gossip to them
  (pings, pulls) crosses the Speaker's relay too, one hop, by design (JS-W-11). The stage 4
  assertion therefore isolates the pages' own traffic by comparison with a quiet window. A
  per-source-and-target view would let a test assert on a pair directly.
- **The vote grant must name the Citizen's PeerId before the tab exists.** AGENT granularity
  comes from an agent-level grant, and a grant list admits only the peers and agents it names, so
  the launcher mints the Citizen's identity in a keystore, names it in `grants.vote`, serves the key
  as `/citizen-key.json`, and the resident worker seeds its IndexedDB key store from it before the
  host starts. In a deployment the Citizen's identity would come from the tab and the grant from
  the operator, or the fleet would run under a profile whose authorizer counts per agent without
  a static list.
- **`/citizen-key.json` is for the demo and the test only.** The file holds the Citizen's private
  key, and the key then travels in the resident worker's URL as a query string. The launcher answers
  the route only to a request whose socket address is a loopback address and whose `Host` header names
  `127.0.0.1`, `localhost`, or `[::1]` (the second check keeps a page on another site from reading the
  key by pointing a name of its own at 127.0.0.1); every other request gets 403, and the gallery
  listens on 127.0.0.1 in any case. A reverse proxy on the same machine would present a loopback
  address to the first check, so none belongs in front of the demo. Under Compose nothing serves the
  route (see the Compose paragraph of [Run the council](running.md)).
- **Who leads first is arranged, and the kill follows the leader.** The Speaker's peer is the seed
  and cannot be killed without taking the browsers down, so the desk is formed Floor first, then,
  once the Floor hears a leader, the Speaker, with election seeds whose first timeout is the
  longest the log draws (`Clerks.slowSeed`). The Node clerk, started earlier and already
  canvassing, wins the first election in most runs; in some the Floor clerk does (the two race on
  their timers). The test kills whichever leads: the Node clerk's process, or the Floor peer,
  which `Fleet.restart` closes and starts again on its keystore and its durable log
  (`FileLogStore`, JS-N-06), its senators and clerk seated again, so the second half of the slate
  has its quorum. The Speaker's peer never leads first, and the test asserts that.
- **Two clerks race for every verdict.** Both Java clerks submit a claim for each verdict; the log
  orders them, one installs, and the losing claim still reaches the committed-order listeners
  (issue #16). The test asserts that both seats' logs agree on the first committed claim of every
  verdict rather than that only one claim exists.
- **`archive/wrangler.json` carries two placeholders and one computed value.** The KV namespace id
  (`<your precedents namespace id>`) and the seed URL (`wss://council.example.com:7721/aspace`) are
  values to replace before `wrangler deploy`. `AGENTSPACES_GROUP` holds the group id,
  `z9QChLuUFY2vg9bSaB5tnAbJHFqscSpTPoh7uh9vg3AW`, which needs no replacing: the cell joins the group
  by id, and for this group, whose founding is the text `keeping-it-real-v1`, the id is the multibase
  form (`z` and base58btc) of the SHA-256 of that text's UTF-8 bytes. `groupIdFromFounding("keeping-it-real-v1")`
  of `@agentspaces/client` and `GroupId.fromFounding` in Java both compute it, `tools/run-archive.mjs`
  receives the same value from the launcher (`fleet.groupId()`), and `compose.yaml` passes it as the
  default of `COUNCIL_GROUP_ID`. To compute it again, from this directory:
  `node -e 'import("../../agentspaces-typescript/build/src/index.js").then((m) => console.log(m.groupIdFromFounding("keeping-it-real-v1")))'`.
  A group founded by a signed document hashes the document instead, so the founding text would not
  give its id.
- **The caucus stage needs a browser that can resolve its own ICE candidates.** By default Chromium hides a page's local
  addresses behind mDNS names (`<uuid>.local`). Where the machine does not resolve them, two pages in one browser exchange
  their candidates and never connect, the data channel stays closed, and the test failed after waiting 150 s for the `caucus`
  event (seen on this workstation on 2026-11-04, when a loopback `RTCPeerConnection` pair stayed in ICE state `new`).
  `tools/council-driver.mjs` now launches Chromium with `--disable-features=WebRtcHideLocalIpsWithMdns` beside
  `--ignore-certificate-errors`, which removes the dependency (the same loopback pair opened in 10 ms) and lets the test pass
  here with no preload; every run recorded in [Requirements and the tests that prove them](requirements.md) used the driver as it stands. A browser you open yourself for the manual
  caucus keeps Chromium's default.
- **A claim the log rejected could still win by gossip (a 0.4.0 core gap in the TypeScript voter; the
  0.5.0 source closes it).** Twice in the sessions run while this example was written on 0.4.0 (runs 8 and 14 of the
  test, 2026-10-18), one motion was minuted by both Java clerks at the same millisecond, both minutes
  carrying a `commitIndex` lower than the index of the verdict's claims; both seats held the identical
  committed sequence, the motion had one gavel line, and the Archive's Hansard still ran once. The
  mechanism was in `OrderedLogHost` of `@agentspaces/ordered`: in its "epoch already decided" branch
  (the claim is a duplicate, stale, or conflicting generation) the 0.4.0 host folded the claim into
  the replica by the LEASE_RACE lattice and, when it won there, rumored it, while the Java
  `OrderedTakes.onCommand` only verifies in that branch. A Java seat that had not yet applied that log
  index could then install the rejected claim and adopt a take the log never granted. In 0.5.0,
  `OrderedLogHost.apply` (`agentspaces-typescript/packages/ordered/src/host.ts`) installs nothing
  and gossips nothing in that branch: it announces an authentic claim to the committed-order
  listeners, as Java does. This example keeps its mitigation, the Floor's direct link to the Node
  clerk (its seeds name both the Speaker and the clerk), so claims still reach the leader in stamp
  order. The test's exactly-once assertions stay strict and dump every seat's committed claims in log
  order when a motion carries two minutes.

  A second symptom, seen once on 0.4.0 (run 18): a claim submitted in the instant before the Node leader was
  killed reached the Speaker's seat by the leader's rumour and was adopted and minuted once, while its command
  never committed, so that seat's committed-order listener saw nine claims for ten verdicts; the test tolerates
  one such verdict. Looked for again on 0.5.0 (2026-11-04) in sixteen runs of the test body, five of the test
  itself and eleven of a copy, kept outside this directory, that also printed what each seat committed. All
  sixteen were green. In the eleven copies each Java seat committed a first claim for all ten verdicts, the same
  one at both seats, so the nine-for-ten symptom did not appear, and every motion had one minute and one receipt.
  That is all these runs show. The Node clerk led first and was killed in every run, so the branch where the Floor
  clerk leads and its peer restarts never ran, and a claim in the instant before the kill is a race the runs do
  not aim at; against one in eighteen on 0.4.0, sixteen quiet runs neither confirm the fix nor rule the symptom
  out, and the test keeps its tolerance of one verdict.

  The runs showed something else. In five of the sixteen, one or two verdicts (six of 160 motions) took about 31
  to 33 s to be minuted; the clerk's take lease is 30 s. In the six copies that printed the claims in log order,
  the three stalled verdicts (two in one run) show a first take at epoch 1 that produced no minute, then claims at
  epoch 2, one of which minuted, with the two seats' lists identical; no stall appeared in the runs that show no
  epoch 2. Exactly-once held every time. The cause was not investigated.
