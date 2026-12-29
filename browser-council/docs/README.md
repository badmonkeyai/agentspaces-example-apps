# Browser council documents

The README is short by design: what this example is, how to run it, and what to add to a build. Everything else lives here, one topic per document.

| Document | What it holds |
|---|---|
| [About the browser council](about.md) | The committee in one page, joining from a page with one call, and where the example sits in the layers. |
| [The cast](cast.md) | Thirteen seats, scripted, LLM persona, and the browser Citizen, and why the quorum needs the browser. |
| [The composition](composition.md) | Which runtime realises each piece: Java peers, gallery, resident tab, Node voter, workerd cell, WebRTC caucus, Compose. |
| [Peers and ports](peers-and-ports.md) | Every peer's runtime, what it listens on and dials, and the demo ports. |
| [Run the council](running.md) | Prerequisites, the keyless and live runs, the browser pages to open, the fleet test, and the Compose recipe. |
| [Requirements and the tests that prove them](requirements.md) | Each stage tied to the fleet test's assertions, and the timings observed. |
| [What was and was not run](what-was-run.md) | What ran green, and what was only read: Compose, Wrangler deploy, the live Haiku path, celld. |
| [Notes and gaps found](notes-and-gaps.md) | Relay counters, the Citizen's key, the arranged leader, racing clerks, the Wrangler file, mDNS ICE candidates, and a fixed ordered-log gap. |
