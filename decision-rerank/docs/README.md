# decision-rerank documents

The README is short by design: what this is, the quick start, and how to add it to a build. Everything else lives here, one topic per document. The same run is also written up as a styled [experiment report](https://badmonkeyai.github.io/agentspaces-example-apps/decision-rerank/).

| Document | What it holds |
|---|---|
| [About decision-rerank](about.md) | Guillaume Laforge's idea, what this example changes (where the reranker runs), and the credit. |
| [Results](results.md) | The live run of 1 December 2026: embedding order against `gemini-decision-1`, the fallback, and the planted pages with and without the guardrail policy. |
| [How it works](how-it-works.md) | The three peers and three spaces, Laforge's code next to the fleet code, `FleetScoringModel`, and the guardrail policy. |
| [Running and testing](running-and-testing.md) | Every run mode (no key, live, no guardrail), the tests, and the live FIT. |
| [Notes and caveats](notes.md) | API availability, chat-model choice, the deliberately gullible fixture, and why single runs aren't a benchmark. |
| [Files](files.md) | What each source file and resource is for. |
