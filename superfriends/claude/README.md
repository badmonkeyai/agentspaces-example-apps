# superfriends-claude: The Librarian

**The claude peer of the Superfriends example**, for Micronaut and LangChain4j developers who want to see an AgentSpaces peer on Micronaut. It handles the long documents for the hall: entity lookup, the filing digest, the dossier and the deck. It serves Anthropic's `claude-opus-4-6` to the fleet, runs one of the three trade desks, and can import and export MCP tools (off by default). Without `ANTHROPIC_API_KEY` it runs a scripted model on fixtures.

## Quick start: build, test and run the claude peer

You need JDK 25 (Micronaut 5.2 is Java 25 bytecode) and Maven. The peer reads the shared `superfriends-wire` and `superfriends-common` modules from `~/.m2`, so install them once from the project root:

```
cd ..                                       # the superfriends directory
mvn -q -ntp install -DskipTests -pl wire,common
cd claude
```

Then test, install and run the peer:

```
mvn -q -ntp verify      # the level-0 test, no keys, no network
mvn -q -ntp install     # also writes target/classpath.txt
java -cp target/classes:$(cat target/classpath.txt) ai.badmonkey.agentspaces.superfriends.claude.ClaudeApp
```

The test runs the peer in-JVM beside a plain-Java observer that founds the fleet on a free port; the observer writes requests and reads every result from a space. Run on its own, the peer listens on `127.0.0.1:7803` and seeds from the planner on `127.0.0.1:7801` (`SUPERFRIENDS_BIND`, `SUPERFRIENDS_SEEDS`). To see it work with the others, run `../run-demo.sh`.

## What it is

- Four services on `tasks`: `entity-lookup`, `document-digest` (reads the filings from the content swarm), `report` (the dossier, decision first) and `deck` (six Marp slides built from the dossier).
- `analyst-claude`: writes a `Thesis` and casts Claude's ballot on each position vote.
- A desk volunteer and `executor-claude`, one of three executors racing on the ordered `orders` log.
- MCP import (outside servers as fleet agents) and export (the hall's catalogue as MCP tools), both off by default.

## Add it to your build

The module is `ai.badmonkey.agentspaces.examples:superfriends-claude:0.8.0`, installed into your local Maven repository by `mvn install` in `superfriends/`. It builds on:

- `ai.badmonkey.agentspaces:agentspaces-micronaut-langchain4j` and `agentspaces-micronaut-mcp` 0.8.0, with `agentspaces-micronaut-processor` as an annotation processor, versions from the `agentspaces-dependencies` BOM;
- Micronaut 5.2.1 (`micronaut-platform`): `micronaut-langchain4j-anthropic`, `micronaut-mcp-server-java-sdk`, `micronaut-mcp-client-langchain4j`;
- `superfriends-wire` and `superfriends-common` 0.8.0.

## Where to read next

1. **[The claude peer in depth](../docs/claude-peer.md)**: every piece, the configuration, the test, and how to turn MCP on.
2. **[Superfriends](../README.md)**: the whole fleet and the demo.
3. **[The documents](../docs/README.md)**: the flow of one inquiry, the files in the swarm, and the limits.
4. **The peers it talks to**: the [planner](../planner/README.md) (the seed and the chair), [gpt](../gpt/README.md) (whose filings it reads), [grok](../grok/README.md), and the [graph](../graph/README.md) asset.

## License

Apache License 2.0, Copyright 2026 Bad Monkey, Inc. See [LICENSE](../LICENSE) and [NOTICE](../../NOTICE).
