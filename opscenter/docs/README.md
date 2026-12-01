# opscenter documents

Written for: anyone who read the README and wants the rest of the story.

The README is short by design: what this example is, how to run it, and what to add to a build. Everything else lives here, one topic per document.

| Document | Written for | What it holds |
|---|---|---|
| [About opscenter](about.md) | anyone new to this example | The scenario in one page: an incident, a crash, a quorum, a person's approval, and one irreversible step. |
| [Run the operations center](running.md) | developers who run the demo, staff the console, or run the tests | Every run mode, live models, the console's commands and their gates, and what the tests check. |
| [What is in the fleet](fleet.md) | developers who want to know which peer runs which agent | The twelve peers, their agents and annotations, the six spaces, and why `fleet-control` stays. |
| [Where Spring AI and Embabel come in](spring-ai-and-embabel.md) | Spring AI and Embabel developers | Structured output with a lease-renewing advisor, and a GOAP planner that plans through the fleet's cards. |
| [Why the fleet is wired in code](wired-in-code.md) | Spring Boot developers | What the starter cannot infer here, and the facade the example uses instead. |
| [Dependencies](dependencies.md) | developers who copy this build | The BOM, the pinned versions, and every artifact with what it gives the example. |
| [Limits, stated plainly](limits.md) | developers deciding what this example proves | At-least-once delivery outside the ordered log, in-memory Raft logs, and peer-level attestation. |
