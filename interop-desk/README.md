# Interop desk: six frameworks, two JVMs, one conversation

**An AgentSpaces example for Java developers**, from Bad Monkey AI. One support case is answered by six frameworks in
two JVMs. Each framework does one small job. All of them are members of one AgentSpaces group, call each other as fleet
agents, and read and write one conversation in the fleet's session log. This is a minimal use case that shows the
interoperability. It runs offline on a scripted model, with no API keys and no tokens.
The post about it, with thanks to the frameworks' teams: [Six frameworks, one conversation](../docs/reports/interop-desk/index.html).

## Quick start

You need JDK 21 (or newer) and Maven 3.9, with the AgentSpaces 0.8.0 libraries in `~/.m2` (Java, Spring AI, LangChain4j,
Micronaut, Groovy and `agentspaces-clj`). From this directory:

```
./run-demo.sh
```

The script builds the modules, starts the two JVMs, asks the desk one case, prints the answer, the conversation and the
topic cloud, and stops. The answer looks like this:

```
topic   : billing
answer  : Desk: sorry about the double charge. We refunded it to card [card] and will confirm to [email]. Billing specialist: a duplicate charge reverses within 3 to 5 business days; I read the 2 earlier turns of this case.
verdict : redact: screened against 4 turns of case-A-100
```

- `./run-demo.sh --watch` keeps both JVMs up. The history stays at `http://localhost:8711/cases/A-100/history` and the
  topic cloud at `http://localhost:8711/topics`.
- `./run-demo.sh --no-build --case B-7 --text "My parcel never arrived; card 5500 0000 0000 0004"` asks another
  case. The topic cloud then counts both conversations.
- `./run-demo.sh --no-build --simple` asks the same desk written in four lines (`SimpleDesk`) instead of the graph.
- Logs are under `out/logs/`.

The same run is a test: `mvn -q install -DskipTests && mvn -q -pl fleet-test test`.

## What it is

- Two JVMs in one AgentSpaces group: Spring Boot runs the Spring AI Agent desk, the Embabel classifier, the LangChain4j specialist and the Spring AI model server; Micronaut runs the history endpoint, the Groovy topic cloud and the Clojure guardrail.
- The desk is served twice, as a four-line `AbstractAgent` and as a `GraphAgent` that checkpoints each step and resumes on another replica.
- Every framework reads and writes one conversation in the fleet's session log, and finds the model by its signed `ModelCard`.
- A plain peer, the customer, asks the question; the fleet test checks the case end to end, the card reaching another process, and checkpoint failover across replicas.

## Add it to your build

The example is a standalone Maven project, `ai.badmonkey.agentspaces.examples:interop-desk:0.8.0`, with four modules:

- `wire`: the records and names every JVM shares.
- `spring-desk`: JVM 1.
- `micronaut-desk`: JVM 2, with Java, `src/main/groovy` and `src/main/clojure`.
- `fleet-test`: the customer, and the test that starts both JVMs and checks one case end to end.

It builds on the AgentSpaces 0.8.0 libraries `agentspaces-springai-agent`, `embabel-agentspaces`, `agentspaces-langchain4j`, `agentspaces-micronaut-langchain4j`, `agentspaces-groovy` and `agentspaces-clj`, with Embabel 1.5.2, Micronaut 5.2.1 and Groovy 6.0.0.

## Where to read next

1. **[Six frameworks, one conversation](../docs/reports/interop-desk/index.html)**: the report on this example.
2. **[The developer guide](https://badmonkey.ai/agentspaces/developer-guide.html)**: served agents, session memory, model cards and the framework bridges.
3. **[The documents](docs/README.md)**: who does what, the two desks, the model card, and what the example found.

## License

Apache License 2.0, Copyright 2026 Bad Monkey, Inc. See [LICENSE](../LICENSE).
