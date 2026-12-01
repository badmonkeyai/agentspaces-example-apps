# The cast

Written for: Java developers new to AgentSpaces who start with the petclinic fleet.

The demo and the flow test both seat six peers and five agents.

| Peer | Agent | Annotation | Booking log |
|---|---|---|---|
| `front-desk` | none: plain code that writes requests and reads charts | `space.write` | voter |
| `triage-nurse` | `Nurse` | `@SpaceNotify` | |
| `scheduler` and `scheduler-2` | `Scheduler`, one on each | `@SpaceReduce(mode = ORDERED)` | voter |
| `dr-song` (the on-call vet) and `dr-ruiz` | `Vet` | `@SpaceNotify` | |

The six peers of the demo listen on `127.0.0.1` ports 7781 to 7786; the front desk
is the seed. The test takes a free port for each peer.

The booking log has three voters: the two schedulers' peers and the front desk. A
scheduler's peer must vote, since the reduce takes through its own peer's log. The
front desk schedules nothing; its vote keeps the log working while either
scheduler's peer is down, because a three-voter log needs any two.
