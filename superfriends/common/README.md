# superfriends-common: the shared helpers

**The helpers every Superfriends Java peer uses and no framework owns**, for developers reading or changing a peer. It holds the level-0 fixtures and the scripted model's answers, the hall's tags and leases, the ordered-desk rendezvous, the graph and vector asset clients, the "ask the graph first" recall, and the content-swarm helpers. It sits on the AgentSpaces core modules alone, so the Spring, Micronaut and plain-Java peers share it.

## Quick start: build and test the common module

You need JDK 21 or newer and Maven. It depends on `superfriends-wire`, so install that first:

```
cd ..                                       # the superfriends directory
mvn -q -ntp install -DskipTests -pl wire
cd common
mvn -q -ntp verify            # ScriptedTest and KeysTest, no keys, no network
mvn -q -ntp install           # puts superfriends-common 0.8.0 in ~/.m2 for the peers
```

The tests check that the ACME and NIMBUS fixtures load, that the three vendor personas split the vote the way the plan says (ACME buy-buy-hold, NIMBUS hold-sell-sell), that task markers drive the scripted answers, and that no vendor API key reaches a test JVM.

## What it is

- **Level 0**: `Fixtures` and `Fixture` (two fictional tickers in `fixtures/*.json`), `Scripted` (the scripted model with three personas), `Keys`, `FilingDocuments`.
- **Hall conventions**: `Tags`, `Leases`, `Questions` (the chair's vote question), `Bids` (the auction price), `Cards`, `Refs`, `Json`, `Await`.
- **The desk**: `Rendezvous` forms the Raft-backed ordered log over the desk volunteers' cards; `DeskLog` stamps each fill's log index.
- **Assets and files**: `Assets` (graph and vector queries), `Recall` (the context passed to every model call), `Swarm` (publish and fetch over the content swarm).

## Add it to your build

The module is `ai.badmonkey.agentspaces.examples:superfriends-common:0.8.0`, installed into your local Maven repository by `mvn install` in `superfriends/`:

```xml
<dependency>
  <groupId>ai.badmonkey.agentspaces.examples</groupId>
  <artifactId>superfriends-common</artifactId>
  <version>0.8.0</version>
</dependency>
```

It brings `superfriends-wire` and these AgentSpaces 0.8.0 modules (versions from the `agentspaces-dependencies` BOM): `agentspaces-api`, `-common`, `-identity`, `-discovery`, `-space`, `-capabilities`, `-agent`, `-connect-core` and `-content`, with Jackson 2.21.7.

## Where to read next

1. **[Superfriends](../README.md)**: the whole fleet and the demo.
2. **[The documents](../docs/README.md)**: [the cast](../docs/the-cast.md) and its personas, [one inquiry](../docs/one-inquiry.md) step by step, and [files in the swarm](../docs/files-in-the-swarm.md).
3. **The modules around it**: [wire](../wire/README.md) underneath; the peers that use it, [grok](../grok/README.md), [gpt](../gpt/README.md), [claude](../claude/README.md), [planner](../planner/README.md) and [search](../search/README.md); and the [fleet-test](../fleet-test/README.md).

## License

Apache License 2.0, Copyright 2026 Bad Monkey, Inc. See [LICENSE](../LICENSE) and [NOTICE](../../NOTICE).
