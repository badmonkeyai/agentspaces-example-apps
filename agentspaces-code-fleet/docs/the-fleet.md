# The fleet

Written for: Java developers who finished the petclinic fleet and read the code fleet next.

Six peers in one JVM, over real TCP on loopback, in one group (`code-fleet`, a
literal founding, open membership). The coordinator is the seed; the other five
dial it. Only five peers host an agent.

| Peer | Port in the demo | Agent |
| --- | --- | --- |
| `coordinator` | 7571 (the seed) | none: `main` and the test write the issues and read the CI results |
| `coder-frontend` | 7572 | `Coder`, expertise `frontend`, 3.0 per unit |
| `coder-backend` | 7573 | `Coder`, expertise `backend`, 3.0 per unit |
| `coder-sweeper` | 7574 | `Coder`, expertise `any`, 2.0 per unit, dies after 2 changes |
| `review-a` | 7575 | `Reviewer`, skill 10 |
| `review-b` | 7576 | `Reviewer`, skill 10 |

The demo's ports are fixed, so two demos at once collide. The test takes a free
port per peer. The agents publish no cards: `register(..., null)` passes the facade
no `DiscoveryService`, so coders find work by entry type in the space.
