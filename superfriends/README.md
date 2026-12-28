# Superfriends: three model vendors, three frameworks, one fleet

**An AgentSpaces example for Java and Clojure developers**, from Bad Monkey AI. Grok, GPT and Claude each arrive on a different framework (plain Java, Spring Boot, Micronaut), join one peer-to-peer fleet, share one model service, and run a small OSINT research desk together: services enrich a shared knowledge graph, the three models vote buy, sell or hold, a paper trade runs exactly once, and Claude writes the dossier. It runs offline on fixtures, with no API keys. Nothing here is investment advice: the tickers are fictional and the paper book is not a brokerage.

## Quick start: run one inquiry through the whole fleet

You need JDK 25, Maven 3.9, and the Clojure CLI for the graph peer (without it the graph is skipped and the demo still runs). No API keys are needed: each vendor peer serves a scripted model that answers from fixtures.

**1. Run the demo.** From this directory:

```
./run-demo.sh
```

The script builds every module (`mvn -q -ntp install -DskipTests`), starts the planner, gpt, claude, grok and graph peers on `127.0.0.1:7801` to `7806`, opens one inquiry about the fictional ticker ACME, prints the dossier, and stops the fleet. It takes about two minutes, most of it the build and a 45-second wait for the peers' cards.

**2. Read the result.** The last lines look like this:

```
closed: decided: position buy by {buy=2, hold=1, sell=0}; dossier by claude over 16 findings

the file pack, from the content swarm:
  chart.svg      1251 bytes, 1 piece(s), bafkrei..., published by gpt, fetched from gpt, planner
  dossier.md     5676 bytes, 1 piece(s), bafkrei..., published by claude, fetched from claude, planner
  deck.md        3278 bytes, 1 piece(s), bafkrei..., published by claude, fetched from claude, planner
saved under .../superfriends/out/INQ-...
stopping the fleet
```

The three files are under `out/<inquiryId>/`, and each peer's log under `out/logs/`. The dossier opens with the decision: the verdict and tally (buy, 2 to 1, in this run), any dissent, the paper fill, and a line that names the fictional fixture the data comes from. The summary, the theses, the evidence (each text once, with every service that reported it), the position, the sentiment and the sources follow. The deck has six slides built from the dossier: Question, Decision and tally, the theses, Key evidence, Risks and Sources.

**3. Keep the fleet up and look around.** The same run, without the build, then the fleet stays up:

```
./run-demo.sh --no-build --watch --join-search
```

- The planner's console is at `http://localhost:7890/` (token `superfriends-operator`).
- The graph peer's analyst UI is at `http://localhost:7893/`.
- `--join-search` starts a late-joining web-search peer, and the chair uses it with no restart.
- Ctrl-C stops every peer.

If a port is taken, move the fleet with `SUPERFRIENDS_PORT_BASE`, `SUPERFRIENDS_CONSOLE_PORT` and `SUPERFRIENDS_GRAPH_HTTP_PORT`. [Running the demo](docs/running.md) lists every option and the test commands.

## What it is

- Six peers on four stacks: plain Java with LangChain4j (grok, search), Spring Boot with Spring AI (gpt, planner), Micronaut with LangChain4j (claude), and Clojure with DataScript (graph).
- A **common room**: one model service, one chat memory and one usage ledger over the model wire, so any peer calls any vendor's model.
- A **hall of trading**: services on an auction, a knowledge graph and a vector store, a quorum vote, an exactly-once trade on an ordered log, and files over the content swarm.
- Optional live models (`XAI_API_KEY`, `OPENAI_API_KEY`, `ANTHROPIC_API_KEY`), and an Embabel GOAP planner in the chair's seat under `mvn -Pembabel`.

## Add it to your build

Superfriends is a set of standalone projects, not a library. Each peer builds on AgentSpaces 0.8.0 from Maven Central, and imports its versions from the AgentSpaces BOM:

```xml
<dependency>
  <groupId>ai.badmonkey.agentspaces</groupId>
  <artifactId>agentspaces-dependencies</artifactId>
  <version>0.8.0</version>
  <type>pom</type>
  <scope>import</scope>
</dependency>
```

- grok and search: `agentspaces-runtime` and `agentspaces-langchain4j`, with LangChain4j 1.20.0.
- gpt and planner: `agentspaces-spring-boot-starter` and `agentspaces-springai`, with Spring Boot 4.1.1 and Spring AI 2.1.0-RC2; the planner adds `agentspaces-console`, and `embabel-agentspaces` with Embabel 1.5.2 under `-Pembabel`.
- claude: `agentspaces-micronaut-langchain4j` and `agentspaces-micronaut-mcp`, with Micronaut 5.2.1 on Java 25.
- graph: `ai.badmonkey.agentspaces/agentspaces-clj`, `agentspaces-datascript` and `agentspaces-connect-core` 0.7.0 in `deps.edn`.

Each module README names its own coordinates.

## Where to read next

1. **[The developer guide](https://www.badmonkey.ai/agentspaces/developer-guide.html)**: the AgentSpaces concepts this example uses, from spaces and leases to votes and the content swarm.
2. **[The Superfriends guide](https://www.badmonkey.ai/agentspaces/superfriends-guide.html)**: this example, chapter by chapter, with diagrams.
3. **[The AgentSpaces repository](https://github.com/badmonkeyai/AgentSpaces)**: the libraries every peer builds on.
4. **The modules**, one README each:
   - [wire](wire/README.md): the hall's records and names, shared by every peer.
   - [common](common/README.md): fixtures, the scripted model, and the helpers every peer uses.
   - [grok](grok/README.md): The Street, plain Java and LangChain4j.
   - [gpt](gpt/README.md): The Analyst, Spring Boot and Spring AI.
   - [claude](claude/README.md): The Librarian, Micronaut and LangChain4j.
   - [planner](planner/README.md): the chair and the console, Spring Boot (and Embabel).
   - [search](search/README.md): the newcomer that joins a running fleet.
   - [graph](graph/README.md): the knowledge-graph asset and the analyst UI, Clojure.
   - [fleet-test](fleet-test/README.md): the six-JVM scenario test and the demo's inquirer.
5. **[The documents](docs/README.md)**: everything this README leaves out, one topic per document, each with the reader it is written for, plus the design ([PLAN.md](PLAN.md)) and the build contract ([CONTRACT.md](CONTRACT.md)).

## License

Apache License 2.0, Copyright 2026 Bad Monkey, Inc. See [LICENSE](LICENSE) and [NOTICE](../NOTICE).
