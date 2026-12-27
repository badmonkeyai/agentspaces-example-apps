# Experiment reports

[`reports/`](reports/README.md) holds our experiment reports, a static site in the Bad Monkey style that
`.github/workflows/pages.yml` publishes to GitHub Pages at <https://badmonkeyai.github.io/agentspaces-example-apps/>.
Each report gives the question, the answer, the setup, and the results with the file each number comes from. Newest first:

- [model-desk](reports/model-desk/index.html) (2026-12-11): one Spring AI Agent desk on three JVMs, through a killed
  replica, a model server that leaves, a rule that asks a person, and a fooled model, on AgentSpaces 0.8.0.
- [interop-desk](reports/interop-desk/index.html) (2026-12-06): six frameworks in two JVMs answer one support case in
  one conversation, on AgentSpaces 0.8.0-SNAPSHOT.
- [springai-jev](reports/springai-jev/index.html) (2026-12-01): a Spring AI and TypeSafe Jev support desk on nine
  peers, on AgentSpaces 0.7.0; all nine criteria held in run B, in 13.5 s.
- [decision-rerank](reports/decision-rerank/index.html) (2026-12-01): `gemini-decision-1` as a fleet reranking
  service, with a fallback scorer and a guardrail policy.
