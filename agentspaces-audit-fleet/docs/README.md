# Audit fleet documents

Written for: anyone who ran the audit from the README and wants the rest of the story.

The README is short by design: what the audit fleet is, how to run it, and the coordinates it builds on. Everything else lives here, one topic per document. Read them in the order of the table.

| Document | Written for | What it holds |
|---|---|---|
| [About the audit fleet](about.md) | Java developers who finished the code fleet | The audit scenario, what this fleet adds, and the libraries it uses. |
| [What it shows](what-it-shows.md) | Java developers who finished the code fleet | Content-addressed scanning, the signed quorum vote, cross-discipline trust, and the rolled-up verdict. |
| [The panel, made concrete](the-panel.md) | Java developers who finished the code fleet | Four planted findings and how the trust-weighted panel lands on each. |
| [Whose ballot is it](whose-ballot-is-it.md) | Java developers who ask how a ballot is attributed | Certified agent keys per peer, and one counted ballot per peer. |
| [Who may vote](who-may-vote.md) | Java developers who ask who the electorate is | The `VOTE` grant, and the fourth peer whose ballot every tally ignores. |
| [The agents are annotations](the-agents-are-annotations.md) | Java developers who finished the code fleet | Scanners, panelists, and the lead as `@SpaceNotify`, `@Ballot`, and `@OnDecision` classes. |
| [Running and testing the audit fleet](running-and-testing.md) | Java developers who run the audit | The commands, the demo's ports, and what each of the five tests asserts. |
| [What the record does and does not do](what-the-record-does.md) | Java developers who would keep an audit record | Two-hour leases, a fixed quorum of three, and one target at a time. |
| [Where to take it](where-to-take-it.md) | Java developers who want an audit of their own | Real scanners, a new discipline, the fleet console, and audits across organizations. |
