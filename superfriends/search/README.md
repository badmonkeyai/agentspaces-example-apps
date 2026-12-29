# superfriends-search: the newcomer

**The search peer of the Superfriends example**, for developers who want to see a service join a fleet that is already at work. It is plain Java with no model of its own and one service, `web-search`. Start it while an inquiry is running: it seeds from the planner, publishes its card, and the chair asks it on the next inquiry. No registry, no restart and no configuration change on any other peer.

## Quick start: build, test and run the search peer

You need JDK 21 or newer and Maven. The peer reads the shared `superfriends-wire` and `superfriends-common` modules from `~/.m2`, so install them once from the project root:

```
cd ..                                       # the superfriends directory
mvn -q -ntp install -DskipTests -pl wire,common
cd search
```

Then test, package and run the peer:

```
mvn -q -ntp verify            # level 0 test: an observer founds the fleet, the peer joins, a request round-trips
mvn -q -ntp package           # also writes target/classpath.txt for the fleet test
java -cp target/classes:$(cat target/classpath.txt) ai.badmonkey.agentspaces.superfriends.search.SearchApp
```

Run on its own, the peer listens on `127.0.0.1:7805` and seeds from the planner on `127.0.0.1:7801` (`SUPERFRIENDS_BIND`, `SUPERFRIENDS_SEEDS`). With the planner up, the console's cards panel shows `web-search` within a card refresh. In the demo, `../run-demo.sh --join-search` starts it.

## What it is

- One service, `web-search`: `@SpaceTake` on `tasks` for `WebSearchRequest`, findings into `knowledge`, one `ServiceDone` back.
- Level 0 answers from the fixtures; set `SUPERFRIENDS_SEARCH_MCP_URL` to call a web-search MCP server instead.
- The card is the registration: the chair and the other peers' tool loops pick it up by its request type.

## Add it to your build

The module is `ai.badmonkey.agentspaces.examples:superfriends-search:0.8.0`, installed into your local Maven repository by `mvn install` in `superfriends/`. It builds on:

- `ai.badmonkey.agentspaces:agentspaces-runtime` 0.8.0, versions from the `agentspaces-dependencies` BOM;
- `dev.langchain4j:langchain4j-mcp` 1.20.0-beta30 with `langchain4j` and `langchain4j-http-client-jdk` 1.20.0, for the live MCP path;
- `com.fasterxml.jackson.dataformat:jackson-dataformat-yaml` (Jackson 2.21.7 BOM), for `search.yaml`;
- `superfriends-wire` and `superfriends-common` 0.8.0.

## Where to read next

1. **[The search peer in depth](../docs/search-peer.md)**: what happens when it joins, its settings, what it writes, and its test.
2. **[Superfriends](../README.md)**: the whole fleet and the demo.
3. **[The documents](../docs/README.md)**: the flow of one inquiry and the limits.
4. **The peers it talks to**: the [planner](../planner/README.md) (the seed, and the chair that asks it), and [gpt](../gpt/README.md), [grok](../grok/README.md) and [claude](../claude/README.md), whose tool loops see its card.

## License

Apache License 2.0, Copyright 2026 Bad Monkey, Inc. See [LICENSE](../LICENSE) and [NOTICE](../../NOTICE).
