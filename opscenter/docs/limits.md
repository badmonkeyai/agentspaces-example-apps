# Limits, stated plainly

Written for: developers deciding what this example proves and what it leaves out.

Delivery is at least once outside the `actions` space, so a diagnosis can in rare cases be
produced twice; it is idempotent. Reads come from the local replica. A quorum proves that
three judges agreed, and nothing more. The simulated officer approves whatever the panel
approved; a staffed center sets `OPSCENTER_OPERATOR=console` and waits for a person.

The executors' Raft logs live in memory (`MemoryLogStore`, the default), so a restarted
executor rejoins with an empty log. `OrderedTakes.over(..., store)` takes a `FileLogStore`
per seat when the log has to survive a restart; the demo does not use one because its
executors live as long as the JVM. Every evidence line reads `PEER_ASSERTED`, because each
peer signs with its own key and vouches for the agents it hosts. Giving each agent a
certified key of its own (`PeerIdentity.subordinate`) would make the lines `AGENT_ATTESTED`
and name the agent.
