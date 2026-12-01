# About the intake fleet

Written for: Java developers who finished the audit fleet and read the intake fleet last.

Unstructured documents to compliance, on a peer-to-peer fleet of agents, with a
signed provenance chain a regulator can walk from a scan's content hash to the
filed paperwork. This is the "hard document" pipeline from the AgentSpaces
use-case analysis, built on the shipped AgentSpaces libraries with no central
orchestrator and no broker.

It is the last of the four teaching fleets. It adds one idea to the audit fleet:
evidence as ballots, where the signed extractions themselves are the votes, and a
provenance chain built from content addressing and signed entries.

The project is a standalone Maven project (`ai.badmonkey.agentspaces.flagship:agentspaces-intake-fleet`)
on the AgentSpaces 0.7.0 libraries `agentspaces-api`, `agentspaces-common`,
`agentspaces-identity`, `agentspaces-peering`, `agentspaces-space`, and
`agentspaces-agent`, with `agentspaces-test-measure` for the measured waits of the
tests.
