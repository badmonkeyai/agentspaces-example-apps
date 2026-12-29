# superfriends-wire: the hall's records

**The records and names every Superfriends peer shares**, for developers who add a peer or a service to the example. It holds the hall's Java records (requests, findings, theses, orders, dossiers) and the `Hall` constants (the group, the twelve spaces, the tags, the vote and sentiment prefixes). It has no dependencies, so a Spring, Micronaut, plain-Java or Clojure peer loads the same classes.

## Quick start: build and test the wire module

You need JDK 21 or newer and Maven. From this directory:

```
mvn -q -ntp verify            # compiles the records and runs ServicesTest
mvn -q -ntp install           # puts superfriends-wire 0.8.0 in ~/.m2 for the other peers
```

Every other module, and the Clojure graph peer, reads `superfriends-wire` from `~/.m2`, so install it before building them (`../run-demo.sh` does this for you). The test checks that every service in the `Services` catalogue builds its own request type, and that the catalogue splits nine gather services from three report services.

## What it is

- `Hall`: the group (`superfriends`, founding `superfriends-v1`), the twelve spaces, the tags, `position:` and `sentiment:` prefixes, the asset and desk names.
- `Services`: the catalogue the chair plans with: each service's name, request type, home peer, phase, and whether it is perishable.
- The records: one request per service (`XSearchRequest`, `FilingsRequest`, ...), and `Finding`, `Entity`, `Relation`, `Thesis`, `TradeOrder`, `Fill`, `PositionBook`, `Dossier`, `Deck`, `Chart`, `Artifact` and the rest.
- Plain records and strings only, with no dependency: the wire every peer agrees on.

## Add it to your build

The module is `ai.badmonkey.agentspaces.examples:superfriends-wire:0.8.0`, installed into your local Maven repository by `mvn install` in `superfriends/`:

```xml
<dependency>
  <groupId>ai.badmonkey.agentspaces.examples</groupId>
  <artifactId>superfriends-wire</artifactId>
  <version>0.8.0</version>
</dependency>
```

A Clojure peer names it as `ai.badmonkey.agentspaces.examples/superfriends-wire {:mvn/version "0.8.0"}`.

## Where to read next

1. **[Superfriends](../README.md)**: the whole fleet and the demo.
2. **[The documents](../docs/README.md)**: the flow of one inquiry, which records each step writes, and the build contract ([CONTRACT.md](../CONTRACT.md)) that fixes the spaces, records and leases.
3. **The modules that use it**: [common](../common/README.md), every peer ([grok](../grok/README.md), [gpt](../gpt/README.md), [claude](../claude/README.md), [planner](../planner/README.md), [search](../search/README.md), [graph](../graph/README.md)), and the [fleet-test](../fleet-test/README.md).

## License

Apache License 2.0, Copyright 2026 Bad Monkey, Inc. See [LICENSE](../LICENSE) and [NOTICE](../../NOTICE).
