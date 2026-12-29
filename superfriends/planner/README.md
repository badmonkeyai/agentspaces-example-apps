# superfriends-planner: the chair

**The planner peer of the Superfriends example**, for Spring Boot developers who want to see a fleet coordinated through annotations rather than a central orchestrator. It is the fleet's seed (`127.0.0.1:7801`) and the chair of the hall: it plans each inquiry's services, joins the evidence, opens the vote, places the paper trade, and keeps the ledger and the console. It serves no model and holds no key. Under `-Pembabel`, Embabel's GOAP planner can sit in the chair's seat.

## Quick start: build, test and run the planner

You need JDK 21 or newer and Maven. The peer reads the shared `superfriends-wire` and `superfriends-common` modules from `~/.m2`, so install them once from the project root:

```
cd ..                                       # the superfriends directory
mvn -q -ntp install -DskipTests -pl wire,common
cd planner
```

Then test, install and run the peer:

```
mvn -q -ntp verify      # level 0: the planner beside three observer peers, one JVM
mvn -q -ntp install     # also writes target/classpath.txt
java -cp target/classes:$(cat target/classpath.txt) ai.badmonkey.agentspaces.superfriends.planner.PlannerApp
```

Run on its own, the planner listens on `127.0.0.1:7801` with no seeds, and serves the console at `http://127.0.0.1:7890` (token `superfriends-operator`; move it with `SUPERFRIENDS_CONSOLE_PORT`). To see it chair the other peers, run `../run-demo.sh`. For the Embabel seat, `mvn -q -ntp -Pembabel verify` runs both flow tests.

## What it is

- The chair: `@SpaceNotify` plans an inquiry, `@SpaceJoin` gathers the evidence, `@Propose` opens the position vote.
- `@OnEstimate` settles sentiment, `@OnDecision` gates the trade, `@SpaceReduce` folds fills into the position book.
- A desk volunteer and an executor on the ordered `orders` log; the inquiry ledger; the fleet console with three commands.
- Under `-Pembabel`, a second main (`EmbabelPlannerApp`) where Embabel's GOAP planner drives the inquiry through the fleet's cards.

## Add it to your build

The module is `ai.badmonkey.agentspaces.examples:superfriends-planner:0.8.0`, installed into your local Maven repository by `mvn install` in `superfriends/`. It builds on:

- `ai.badmonkey.agentspaces:agentspaces-spring-boot-starter`, `agentspaces-console` and `agentspaces-springai` 0.8.0, versions from the `agentspaces-dependencies` BOM;
- Spring Boot 4.1.1 and Spring AI 2.1.0-RC2 (`spring-ai-client-chat`, `spring-ai-openai`);
- under `-Pembabel`: `com.embabel.agent:embabel-agent-starter` 1.5.2 and `ai.badmonkey.agentspaces:embabel-agentspaces`;
- `superfriends-wire` and `superfriends-common` 0.8.0.

## Where to read next

1. **[The planner in depth](../docs/planner-peer.md)**: every bean, the configuration, the models, and Embabel in the chair's seat.
2. **[Superfriends](../README.md)**: the whole fleet and the demo.
3. **[The documents](../docs/README.md)**: the flow of one inquiry, step by step, and the limits.
4. **The peers it talks to**: [grok](../grok/README.md), [gpt](../gpt/README.md) and [claude](../claude/README.md) (the services and the analysts), [search](../search/README.md) (the newcomer), and the [graph](../graph/README.md) asset it asks for coverage.

## License

Apache License 2.0, Copyright 2026 Bad Monkey, Inc. See [LICENSE](../LICENSE) and [NOTICE](../../NOTICE).
