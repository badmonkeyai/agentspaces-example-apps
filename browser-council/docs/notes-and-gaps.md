# Notes and gaps found

Written for: developers adapting this example, and anyone chasing the gaps it found in the libraries.

These notes cover how the council behaves where the libraries meet the browser: the relay counters, the Citizen's key,
the leader election, the ordered log, the archive cell, and the caucus.

- **Relay counters are per target.** `PeerNode.relayStats(groupId)` counts frames per relayed-to
  member. The Floor peer has no direct link to the browser pages, so its membership gossip to them
  (pings, pulls) crosses the Speaker's relay too, one hop, by design. The stage 4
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
  (`FileLogStore`), its senators and clerk seated again, so the second half of the slate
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
  their candidates and never connect, and the data channel stays closed. `tools/council-driver.mjs` launches Chromium with
  `--disable-features=WebRtcHideLocalIpsWithMdns` beside `--ignore-certificate-errors`, which removes the dependency; every
  run recorded in [Requirements and the tests that prove them](requirements.md) used the driver as it stands. A browser you
  open yourself for the manual caucus keeps Chromium's default.
- **The ordered log installs only the claims it commits.** For a duplicate, stale, or conflicting claim,
  `OrderedLogHost.apply` in `@agentspaces/ordered` (`agentspaces-typescript/packages/ordered/src/host.ts`) installs
  nothing and gossips nothing; it announces an authentic claim to the committed-order listeners, as the Java
  `OrderedTakes.onCommand` does. The Floor's seeds name both the Speaker and the Node clerk, so claims reach the leader
  in stamp order. The test's exactly-once assertions are strict, and when a motion carries two minutes the test dumps
  every seat's committed claims in log order. It tolerates one verdict whose claim reached the Speaker's seat by the
  leader's rumour in the instant before the leader was killed, so that seat's committed-order listener sees nine claims
  for ten verdicts.
- **A verdict can wait out the clerk's 30 s take lease.** Now and then a verdict takes 31 to 33 s to be minuted (six of
  160 motions across sixteen runs on 0.5.0): its first take, at epoch 1, produces no minute, and a claim at epoch 2
  minutes it once the lease lapses. Both seats' committed lists stay identical, and exactly-once holds.
