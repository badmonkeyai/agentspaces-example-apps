# Why the fleet is wired in code

Written for: Spring Boot developers who wonder why this example does not use the starter.

The Spring Boot starter binds `@SpaceTake`, `@SpaceNotify`, `@Ballot`, `@OnDecision` and
`@CapabilityRef` beans and provides the vote and aggregate capabilities. Two things in this
scenario it does not do: the ordered log runs over a fixed member set the starter cannot
infer, and a quorum needs one voter per peer, so the three judges have to be three peers.
The fleet is therefore built the way the numbered examples build theirs, through the
`AgentSpaces` facade, with `group.provide(vote)` and `group.ordered(space, coordinator)`.
The Party Bus demo makes the same choice.
