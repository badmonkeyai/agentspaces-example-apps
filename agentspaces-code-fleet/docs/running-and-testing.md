# Running and testing the code fleet

Written for: Java developers who run the swarm and want to know what its flow test proves.

Requires JDK 21 and Maven. The AgentSpaces 0.7.0 libraries resolve from Maven Central.
No API key and no model are involved.

```
mvn test           # the swarm as a flow test over real TCP
./run-demo.sh      # the live demo (mvn -q compile exec:java): nine issues, one worker dying, all CI green
```

The flow test (`CodeFleetTest`, one test, about 9 seconds) asserts that CI passed for nine
distinct issues even though a worker is configured to die, that nine distinct issues have a
completed change, that the sweeper authored at most the two changes it managed before dying,
that at least two agents contributed, that the sweeper died and the issue it held was
completed by another coder and passed CI, and that every change's authenticated issuer is the
agent named in `byAgent` and carries `AGENT_ATTESTED`. It does not assert the price or delay of
the re-run, that each winner was the lowest bidder, or that no duplicate was ever written (both
distinct-id checks tolerate one). The surefire output shows the sweeper's deliberate crash as a
warning.
