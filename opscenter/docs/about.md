# About opscenter

Written for: anyone new to this example who wants the whole story before reading the code.

An incident lands on a shared board. Specialists claim the parts they understand. One
worker dies mid-job and its task comes back. Three judges disagree and a quorum decides.
A person approves what the quorum approved, and a remediation the quorum rejected closes as
rejected with no approval accepted. The irreversible step runs exactly once. The closed
incident carries every piece of evidence, each line naming the peer that signed it.

This is the Autonomous Operations Center flagship from the AgentSpaces pattern catalog,
built as a standalone Java project on the published AgentSpaces 0.7.0 artifacts, Spring AI
2.1 and, under a profile, Embabel 1.5. It runs on a laptop with no API keys.

## Where to go from here

- [Run the operations center](running.md): every way to run it, the console, and the tests.
- [What is in the fleet](fleet.md): the twelve peers, their agents, and the six spaces.
- [Where Spring AI and Embabel come in](spring-ai-and-embabel.md): the model clients and the GOAP planner.
