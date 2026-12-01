# No agent cards, on purpose

Written for: Java developers who wonder why the clinic publishes no agent cards.

`startPeer` registers the group with a `null` discovery service, so the binder
publishes no agent card for the nurse, the schedulers, or the vets. Entry types route
the work here, and nothing in the clinic reads a card. The other two teaching fleets,
Code Fleet and Intake Fleet, do the same. Pass a `DiscoveryService` to
`AgentSpaces.register` and the binder publishes one card per bound agent, as the
audit fleet does.

The booking log's voters do build a `DiscoveryService`, for the `CapabilityRuntime`
that puts the log on the peer's tick. It carries the log's own capability
advertisement (its role and leader lease), not agent cards, and the group's discovery
service stays `null`.
