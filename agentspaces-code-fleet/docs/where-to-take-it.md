# Where to take it

Written for: Java developers who want to grow the swarm into a fleet of their own.

Point the coders at real model backends behind the same `CodeChange` contract, and
the reviewers at a real test runner reporting into `CiResult`; the bid function is
already the seam where you plug in a real cost/latency/quality model per agent. Add
a rejection path that reopens the issue (the `Review.approved` flag is already
there) for a full propose-review-revise loop. Pass a `DiscoveryService` to `register`
to publish the agent cards, and wire the fleet console (`agentspaces-console`) at the
issues space for a live operator view of the auction and command-and-control over the
swarm. Because the stages are decoupled by the spaces, coding capacity and review
capacity scale and fail independently.
