# About the petclinic fleet

Written for: Java developers new to AgentSpaces who start with the petclinic fleet.

The petclinic fleet is a small veterinary clinic run by a handful of agents that coordinate
through one shared space. It uses just the space, `notify`, and one reduce that two schedulers
share; the other example apps add auctions, quorum votes, and content addressing.

The [petclinic fleet guide](https://badmonkey.ai/agentspaces/examples/petclinic-fleet-guide.html)
on the AgentSpaces site walks through this app with diagrams and the code of every step.

The project is a standalone Maven project (`ai.badmonkey.agentspaces.flagship:agentspaces-petclinic-fleet`)
on the AgentSpaces 0.8.0 libraries: `agentspaces-api`, `agentspaces-common`,
`agentspaces-identity`, `agentspaces-peering`, `agentspaces-discovery`,
`agentspaces-space`, `agentspaces-agent`, and `agentspaces-capabilities` for the booking
log, with `agentspaces-test-measure` for the measured waits of the tests.
