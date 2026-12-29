# superfriends-fleet-test: the whole fleet under test

**The whole-fleet scenario test and the demo's inquirer**, for developers who change a Superfriends peer and want to know the fleet still works end to end. The test starts every peer as its own JVM (the graph peer through the Clojure CLI), and drives them from an observer peer in the test's JVM that reads every outcome from a space. The same module holds `Inquire`, the program `run-demo.sh` uses to open an inquiry and collect its files.

## Quick start: run the fleet scenario

You need JDK 25, Maven and the Clojure CLI. The scenario starts the other peers from their `target/classpath.txt`, and the graph peer resolves `superfriends-wire` from `~/.m2`, so install everything first. From the superfriends directory:

```
mvn -q -ntp install -DskipTests
(cd fleet-test && mvn -q -ntp test -Dsuperfriends.fleet=true)
```

It takes a few minutes. A plain `mvn -q -ntp verify` here compiles the module and skips the scenario, which runs only with `-Dsuperfriends.fleet=true`. Peer logs go to `fleet-test/target/logs/<peer>.log`. The peers listen on `127.0.0.1:7901` to `7906` (console `7990`, analyst UI `7993`); if one is taken, add `-Dsuperfriends.port-base=8100` to move them all.

The scenario checks, in order:

1. the common room serves every vendor's model to any peer;
2. a first inquiry is gathered, voted, executed and written up;
3. a repeat inquiry asks the graph first and runs only the perishable services;
4. a newcomer service (the search peer) is picked up by the running chair;
5. a filing outlives the peer that published it (gpt is stopped, claude serves the pieces).

## What it is

- `FleetScenarioTest`: the six-JVM scenario above, on the scripted models (vendor keys never reach the peers).
- `Launcher` starts the peers as child processes; `Observer` is a plain-Java member with no agents.
- `Inquire`: the demo's inquirer (`java -cp ... Inquire ACME "question" [seeds] [timeoutSeconds]`).
- `TrafficAudit` and `HostAudit`: idle-traffic and CPU measurements, one host or two (`../two-host-audit.sh` runs two in containers).

## Add it to your build

The module is `ai.badmonkey.agentspaces.examples:superfriends-fleet-test:0.8.0`, installed into your local Maven repository by `mvn install` in `superfriends/`. It builds on:

- `ai.badmonkey.agentspaces:agentspaces-runtime` and `agentspaces-langchain4j` 0.8.0, versions from the `agentspaces-dependencies` BOM;
- `dev.langchain4j:langchain4j` 1.20.0 and `jackson-dataformat-yaml` (Jackson 2.21.7);
- `superfriends-wire` and `superfriends-common` 0.8.0.

## Where to read next

1. **[Running the demo and the tests](../docs/running.md)**: every way to run the fleet, and every test command.
2. **[Superfriends](../README.md)** and **[the documents](../docs/README.md)**: the whole fleet, one inquiry step by step, and the limits.
3. **The peers it starts**: [planner](../planner/README.md), [gpt](../gpt/README.md), [claude](../claude/README.md), [grok](../grok/README.md), [search](../search/README.md) and [graph](../graph/README.md).

## License

Apache License 2.0, Copyright 2026 Bad Monkey, Inc. See [LICENSE](../LICENSE) and [NOTICE](../../NOTICE).
