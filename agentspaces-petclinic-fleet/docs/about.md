# About the petclinic fleet

Written for: Java developers new to AgentSpaces who start with the petclinic fleet.

**Start here.** This is the gentlest on-ramp to AgentSpaces: a small veterinary
clinic run entirely by a handful of agents that coordinate through one shared
space, on a domain everyone already understands. The other example apps add auctions,
quorum votes, and content addressing; this one is just the space, `notify`, and one
reduce that two schedulers share, so it is the clearest possible picture of what
"coordinate through the space" means.

A guide to this app, with diagrams and the code of every step, is in the AgentSpaces
0.5.0 site: `examples/petclinic-fleet-guide.html`. The guide shows the earlier
scheduler, a `LEASED` reduce with a 500 ms settle window; where the two differ, this
folder's documents and the code are current (see
[One schedule, two schedulers](one-schedule-two-schedulers.md)).

The project is a standalone Maven project (`ai.badmonkey.agentspaces.flagship:agentspaces-petclinic-fleet`)
on the AgentSpaces 0.7.0 libraries: `agentspaces-api`, `agentspaces-common`,
`agentspaces-identity`, `agentspaces-peering`, `agentspaces-discovery`,
`agentspaces-space`, `agentspaces-agent`, and `agentspaces-capabilities` for the booking
log, with `agentspaces-test-measure` for the measured waits of the tests.
