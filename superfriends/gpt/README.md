# superfriends-gpt: The Analyst

**The gpt peer of the Superfriends example**, for Spring Boot and Spring AI developers who want to see an AgentSpaces peer on the Spring starter. It reads the numbers for the hall: filings, fundamentals, the options chain and the chart. It serves OpenAI's `gpt-5` to the fleet, indexes the hall's knowledge as the `vectors` asset, publishes the filings to the content swarm, and runs one of the three trade desks. Without `OPENAI_API_KEY` it runs a scripted model and a hashing embedder.

## Quick start: build, test and run the gpt peer

You need JDK 21 or newer and Maven. The peer reads the shared `superfriends-wire` and `superfriends-common` modules from `~/.m2`, so install them once from the project root:

```
cd ..                                       # the superfriends directory
mvn -q -ntp install -DskipTests -pl wire,common
cd gpt
```

Then test, install and run the peer:

```
mvn -q -ntp verify            # level 0, no keys, no network
mvn -q -ntp install           # also writes target/classpath.txt
java -cp target/classes:$(cat target/classpath.txt) ai.badmonkey.agentspaces.superfriends.gpt.GptApp
```

The tests start a plain-Java observer that founds the fleet on a free port, then the Spring application in the same JVM; every assertion reads a space. Run on its own, the peer listens on `127.0.0.1:7802` and seeds from the planner on `127.0.0.1:7801` (`SUPERFRIENDS_BIND`, `SUPERFRIENDS_SEEDS`). To see it work with the others, run `../run-demo.sh`.

## What it is

- Three gather services on `tasks` (`filings`, `fundamentals`, `options-chain`) and the report-phase `chart`.
- `analyst-gpt`: writes a `Thesis` and casts GPT's ballot; the `vectors` asset over every finding and entity.
- The filing room: every fixture filing published as a file on the content swarm.
- A desk volunteer and `executor-gpt`, one of three executors racing on the ordered `orders` log.

## Add it to your build

The module is `ai.badmonkey.agentspaces.examples:superfriends-gpt:0.8.0`, installed into your local Maven repository by `mvn install` in `superfriends/`. It builds on:

- `ai.badmonkey.agentspaces:agentspaces-spring-boot-starter` and `agentspaces-springai` 0.8.0, versions from the `agentspaces-dependencies` BOM;
- Spring Boot 4.1.1 (`spring-boot-dependencies`) and Spring AI 2.1.0-RC2 (`spring-ai-bom`): `spring-ai-client-chat`, `spring-ai-openai`, `spring-ai-vector-store`;
- `superfriends-wire` and `superfriends-common` 0.8.0.

## Where to read next

1. **[The gpt peer in depth](../docs/gpt-peer.md)**: every piece, the desk, the environment and the tests.
2. **[Superfriends](../README.md)**: the whole fleet and the demo.
3. **[The documents](../docs/README.md)**: the flow of one inquiry, the files in the swarm, and the limits.
4. **The peers it talks to**: the [planner](../planner/README.md) (the seed and the chair), [claude](../claude/README.md) (which reads its filings), [grok](../grok/README.md), and the [graph](../graph/README.md) asset.

## License

Apache License 2.0, Copyright 2026 Bad Monkey, Inc. See [LICENSE](../LICENSE) and [NOTICE](../../NOTICE).
