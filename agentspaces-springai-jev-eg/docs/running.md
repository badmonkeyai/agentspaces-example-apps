# Run the fleet

Written for: developers who run the demo or the test, keyless or with live keys.

```
mvn -q verify                                    # the fleet test on the fixture model and the fixture Jev
mvn -q compile exec:java                         # the demo: nine peers, three tickets, the ledger, console at http://localhost:7595/
ANTHROPIC_API_KEY=... TYPESAFE_API_KEY=... mvn -q compile exec:java    # live: Claude Haiku on the model server, Jev on the judges
```

The two keys are independent. With only `ANTHROPIC_API_KEY` set, Haiku drafts and the fixture
judges; with only `TYPESAFE_API_KEY` set, the fixture drafts and Jev judges. The launcher adds
the `haiku-live` profile to the model-server peer when the first key is set and the `jev-live`
profile to the three judge peers when the second is, so no other peer's configuration uses either key.
The nine peers share one JVM and so one process environment, which makes this boundary one of
configuration; run each peer as its own process and set a key only in the processes that hold it,
and the same boundary becomes an operating-system one.
The AgentSpaces site carries a [walk-through guide](https://badmonkey.ai/agentspaces/examples/springai-jev-guide.html) with diagrams.
Every dependency, AgentSpaces 0.8.0 included, resolves from Maven Central, so the first `mvn`
needs the network and no checkout of the core.

The fixtures make the run deterministic. `FixtureHaiku` is a `ChatModel` whose first draft for
a double-charge ticket is generic on purpose, so the judge has something to fail. `FixtureJev`
is a `TypeSafeApi` whose `systemOne` answers in memory from keyword rules, so the real
`TypeSafeClient`, the real `JevJudge`, and the real question and answer types run unchanged
above it. Live numbers depend on the two APIs; the fixture numbers are in [Numbers measured on the fixture path](measurements.md).
