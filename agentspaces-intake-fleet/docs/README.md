# Intake fleet documents

Written for: anyone who ran the intake pipeline from the README and wants the rest of the story.

The README is short by design: what the intake fleet is, how to run it, and the coordinates it builds on. Everything else lives here, one topic per document. Read them in the order of the table.

| Document | Written for | What it holds |
|---|---|---|
| [About the intake fleet](about.md) | Java developers who finished the audit fleet | The document-intake scenario, what this fleet adds, and the libraries it uses. |
| [What it shows](what-it-shows.md) | Java developers who finished the audit fleet | Intake, extraction, adjudication, and compliance, and the 10-second review wait. |
| [Evidence is counted per member](evidence-per-member.md) | Java developers who ask how the quorum counts | Authenticated extractions, one vote per member, and an auditor that files only the adjudicator's approvals. |
| [The agents are annotations](the-agents-are-annotations.md) | Java developers who finished the audit fleet | The extractor, adjudicator, and auditor as `@SpaceNotify` classes and their cues. |
| [Kept as designed](kept-as-designed.md) | Java developers who look for cards or durability | No agent cards, two names for a scan, and memory-only state. |
| [Running and testing the intake fleet](running-and-testing.md) | Java developers who run the pipeline | The commands, the six flow tests, and what the demo's three scans show. |
| [Where to take it](where-to-take-it.md) | Java developers who want an intake of their own | Real OCR or vision models, a human-review UI, and the fleet console. |
