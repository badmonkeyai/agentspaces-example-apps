# About the code fleet

Written for: Java developers who finished the petclinic fleet and read the code fleet next.

A repository's issues and migration steps become task entries. A fleet of coding
agents bids for them by declared expertise and price, review agents take the
completed changes, and CI results flow back, all over a peer-to-peer fabric with
no dispatcher and no queue broker. Expensive specialist capacity routes itself to
the hard problems in its area while a cheap generalist sweeps the mechanical ones,
and a thousand-step migration survives any worker's death by construction: a
dead worker's lease lapses and another coder takes its step (the flow test runs a worker
that dies mid-run and checks this; see [Running and testing](running-and-testing.md)). It is
built on the AgentSpaces 0.8.0 libraries from Maven Central.

It is the second of the four teaching fleets. It adds one idea to the petclinic
fleet: allocation by auction (`@BidFunction` with `@SpaceTake` on an `AUCTION`
space), with leased takes so a dead worker's task reappears for another.

The project is a standalone Maven project (`ai.badmonkey.agentspaces.flagship:agentspaces-code-fleet`)
on `agentspaces-api`, `agentspaces-common`, `agentspaces-identity`,
`agentspaces-peering`, `agentspaces-space`, and `agentspaces-agent`, with
`agentspaces-test-measure` for the measured waits of the tests.
