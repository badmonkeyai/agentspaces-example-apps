# decision-rerank documents

Written for: anyone who read the README and wants the rest of the story.

The README is short by design: what this is, the quick start, and how to add it to a build. Everything else lives here, one topic per document. The same run is also written up as a styled [experiment report](https://badmonkeyai.github.io/agentspaces-example-apps/decision-rerank/).

| Document | Written for | What it holds |
|---|---|---|
| [About decision-rerank](about.md) | anyone deciding whether this example is worth their time | Guillaume Laforge's idea, what this example changes (where the reranker runs), and the credit. |
| [Results](results.md) | developers and decision makers | The live run of 1 December 2026: embedding order against `gemini-decision-1`, the fallback, and the planted pages with and without the guardrail policy. |
| [How it works](how-it-works.md) | Java and LangChain4j developers | The three peers and three spaces, Laforge's code next to the fleet code, `FleetScoringModel`, and the guardrail policy. |
| [Running and testing](running-and-testing.md) | developers who run it | Every run mode (no key, live, no guardrail), the tests, and the live FIT. |
| [Notes and caveats](notes.md) | anyone relying on the numbers | API availability, chat-model choice, the deliberately gullible fixture, and why single runs aren't a benchmark. |
| [Files](files.md) | developers reading the code | What each source file and resource is for. |
