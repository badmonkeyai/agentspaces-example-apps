# About the audit fleet

Written for: Java developers who finished the code fleet and read the audit fleet next.

A release is audited by a panel of discipline specialists — security, licensing,
privacy — over a peer-to-peer fabric with no central reviewer. Each specialist
scans a content-addressed artifact and raises findings in its own discipline;
every finding is then adjudicated by a **signed quorum vote of the whole panel**,
so a finding is confirmed only when a cross-disciplinary majority stands behind
it; and a lead auditor rolls the confirmed findings into a risk verdict. The
signed ballots and the artifact's content hash are the audit trail. This is the
"multi-disciplinary audit" scenario from the AgentSpaces use-case analysis, built
on the shipped AgentSpaces libraries.

It is the third of the four teaching fleets. It adds one idea to the code fleet:
a collective decision with a signed record, through the `aspace:cap/vote`
capability in QUORUM mode.

The project is a standalone Maven project (`ai.badmonkey.agentspaces.flagship:agentspaces-audit-fleet`)
on the AgentSpaces 0.7.0 libraries `agentspaces-api`, `agentspaces-common`,
`agentspaces-identity`, `agentspaces-peering`, `agentspaces-discovery`,
`agentspaces-space`, `agentspaces-agent`, and `agentspaces-capabilities` (the vote
capability), with `agentspaces-test-measure` for the measured waits of the tests.
