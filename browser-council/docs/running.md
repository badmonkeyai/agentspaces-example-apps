# Run the council

Written for: developers who run the demo, the fleet test, or the Compose recipe.

Prerequisites: JDK 21, Maven (the AgentSpaces 0.7.0 libraries resolve from Maven Central through the `agentspaces-dependencies` BOM), Node 22 or later, and the built TypeScript workspace two
directories up (`agentspaces-typescript` with `npm run build` and `npm run build:packages` done,
and its `node_modules` holding esbuild, Playwright with Chromium, and workerd). The example resolves
the `@agentspaces/*` packages and the tools from that workspace (`tools/paths.mjs`); `npm install`
here is optional and links the same packages by `file:` path.

**No keys.** The personas answer through the fixture; the session runs end to end.

```
cd agentspaces-example-apps/browser-council
mvn -q -o compile exec:java
```

The launcher builds the pages (`node tools/build.mjs`), starts the Speaker's and the Floor peer,
the Node clerk, the Archive on workerd when it is installed, and a headless Citizen, prints the
gallery URL (`http://127.0.0.1:8787/`), and tables the ten motions one by one. Open the gallery in
your browser to watch; open `/resident.html` to see the Citizen's seat; open `/caucus.html?role=acceptor`
and `/caucus.html?role=dialer` in two tabs for the caucus (add `stun=stun:host:3478` or
`turn=turn:host:3478&turnUser=name&turnCredential=secret` to both addresses to gather candidates through a STUN or TURN server). Set `COUNCIL_HEADLESS_CITIZEN=false` to
take the Citizen's seat yourself: the committee then waits for your tab before any motion closes.
The browser dialing `wss` sees the Speaker's identity-endorsed certificate; headless Chromium is
launched ignoring certificate errors, and your own browser will ask you once.

**With keys.** Set `ANTHROPIC_API_KEY` and run the same command: the Speaker's peer serves Claude
Haiku through the `model-requests` space and the five personas speak in character.

**The fleet test.**

```
mvn -o test -Dcouncil.required=true
```

Without `-Dcouncil.required=true` the test skips when Node, the built workspace, Playwright, or
workerd is missing. It runs the whole session headless: see [Requirements and the tests that prove them](requirements.md).

**Compose.** `docker compose build && docker compose up` from this directory builds the Java image
(both peers, one image, the role as the command), the Node image (the `agentspaces-typescript`
workspace installed and built inside it, plus this example's tools and bundles; the Node clerk and
the Archive share it), nginx for the gallery (a second stage of the Node Dockerfile, serving the pages the
first stage bundled), and coturn as a STUN and TURN server for the caucus pages. The Node image and
the gallery build from the AgentSpaces workspace root (`context: ../..` in `compose.yaml`), because
they need `agentspaces-typescript` beside this directory and a build context cannot reach above its
own root; `docker/node.Dockerfile.dockerignore` sends only the two directories they need, without any
`node_modules` or `build` directory. The gallery's `config.json` (`docker/gallery.conf`) lists the coturn
container under `iceServers`, which `site/caucus.ts` passes to `WebRtcBinding.install`; the credential
`caucus:whipnotes` is a demo value that every page can read. `clerk/clerk.yaml` needs
the two Java clerks' PeerIds (print them with `agentspaces-node id` over the `keys` volume), and the
Archive takes the group id from `COUNCIL_GROUP_ID`, which defaults to the id of the founding (see
[Notes and gaps found](notes-and-gaps.md)). The Java peers take `COUNCIL_VOTE_GRANTS` (the peer ids that may vote, plus `<speaker peer id>/speaker`,
the entry that puts the vote at AGENT granularity), `COUNCIL_MODEL_SERVER` (the speaker's peer id, the one
peer that serves the model), and `COUNCIL_MEMBERS` (the three clerks' PeerIds) once those ids are known.
The in-process launcher does all of this by itself, which is why the demo and the test use it. It also
does two things the recipe does not: only `CouncilFleet` writes `Motion` entries into `motions`, and only
its gallery serves `/citizen-key.json`, so a Compose fleet sits at rest until an operator tables a motion and
gives the resident page a key whose peer id the vote grant names, and no motion reaches the quorum of eleven
without the Citizen.
