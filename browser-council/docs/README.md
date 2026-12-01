# Browser council documents

Written for: anyone who read the README and wants the rest of the story.

The README is short by design: what this example is, how to run it, and what to add to a build. Everything else lives here, one topic per document.

| Document | Written for | What it holds |
|---|---|---|
| [About the browser council](about.md) | anyone new to this example | The committee in one page, joining from a page with one call, and where the example sits in the layers. |
| [The cast](cast.md) | anyone who wants to meet the senators | Thirteen seats, scripted, LLM persona, and the browser Citizen, and why the quorum needs the browser. |
| [The composition](composition.md) | developers mapping pieces to code | Which runtime realises each piece: Java peers, gallery, resident tab, Node voter, workerd cell, WebRTC caucus, Compose. |
| [Peers and ports](peers-and-ports.md) | developers who run the example | Every peer's runtime, what it listens on and dials, and the demo ports. |
| [Run the council](running.md) | developers who run the demo, the test, or Compose | Prerequisites, the keyless and live runs, the browser pages to open, the fleet test, and the Compose recipe. |
| [Requirements and the tests that prove them](requirements.md) | reviewers | Each JS-K-06 stage tied to the fleet test's assertions, and the timings observed. |
| [What was and was not run](what-was-run.md) | reviewers deciding how far to trust each part | What ran green, and what was only read: Compose, Wrangler deploy, the live Haiku path, celld. |
| [Notes and gaps found](notes-and-gaps.md) | developers adapting the example, and library maintainers | Relay counters, the Citizen's key, the arranged leader, racing clerks, the Wrangler file, mDNS ICE candidates, and a fixed ordered-log gap. |
