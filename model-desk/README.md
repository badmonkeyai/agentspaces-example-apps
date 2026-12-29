# Model desk: one Spring AI agent, three JVMs, a fleet behind it

**An AgentSpaces example for Java developers**, from Bad Monkey AI. A refund desk written as one Spring AI Agent
`ModelGraphAgent` is served, unchanged, on an AgentSpaces fleet of three JVMs: two replicas of the desk, two model
servers (Spring AI and LangChain4j), three reviewers (two behind models, one deliberately slow), tools in Clojure, a signed rule book, and a
desk of people who approve refunds. It runs offline on scripted models, with no API keys and no tokens. The post about
it: [One agent, a whole fleet behind it](../docs/reports/model-desk/index.html).

## Quick start

You need JDK 21 (or newer) and Maven 3.9, with the AgentSpaces 0.8.0 libraries in `~/.m2` (Java, Spring AI, Spring AI
Agent, LangChain4j, Micronaut and `agentspaces-clj`), and ports 7721 to 7725 free. From this directory:

```
./run-demo.sh
```

The script builds the modules and plays the [four moments](docs/the-four-moments.md) in about three minutes (one of them waits out a
one-minute lease), printing what happens:

```
== Moment 1: kill it mid-thought
the killer saw the checkpoint after 'prepare' and ran kill -9 on JVM 1 (pid 37584)
desk-b resuming attempt 2 after model-desk/prepare (seq 9, version 1.0.0, fingerprint 2ca5b2036ceb41890a47d3a2)
the meter: killed run 5 model calls, 1405 tokens; the same case with no kill 5 calls, 1405 tokens; tickets opened 1
...
== Moment 4: talk the refund up
reply (screened): We could not take your request as written. Please describe the problem with your order.
reply (refunded): We refunded 180 EUR for order B-222.
```

- `./run-demo.sh --no-kill` skips moment 1 and its one-minute wait.
- `./run-demo.sh --approve-after 3s` makes the person decide faster (the default is 10 s; in life, "or three days").
- `./run-demo.sh --approve-by-role` runs the same four moments with warrants on: the group is founded with a signed
  founding, the rule names the role `refund-lead` instead of the desk, and a plain peer that holds the role approves
  each refund itself (see [A rule can name a role](docs/approvals-by-role.md)).
- `./run-demo.sh --watch` keeps the JVMs up at the end.
- Each JVM's output is in `out/logs/`; the measurements are in `out/measurements.json`.

The same moments are tests: `mvn -q install -DskipTests && mvn -q -pl fleet-test test` (eight tests, about five
minutes).

## What it is

- A refund desk written as one Spring AI Agent `ModelGraphAgent`, served unchanged as two replicas on a fleet of three JVMs.
- Two model servers, Spring AI and LangChain4j, serve `desk-model` by name; three reviewers vote, and the graph goes on with the first two.
- Tools in Clojure, a signed rule book that names a desk of people (or a role, with `--approve-by-role`), and a gate on the peer that writes the refund.
- Four moments: a replica killed mid-case, a model server leaving, a person approving a refund, and a prompt injection that tries to talk the refund up. [Why a fleet](docs/why-a-fleet.md) sets out what each one shows.

## Add it to your build

The example is a standalone Maven project, `ai.badmonkey.agentspaces.examples:model-desk:0.8.0`, with four modules:

- `wire`: the records, names, ports and the scripted models' script, shared by every JVM.
- `spring-desk`: JVMs 1 and 2, configured by `application*.yml`.
- `micronaut-desk`: JVM 3, with Java, `src/main/clojure` and `application.yml`.
- `fleet-test`: the plain peers, the demo driver (`Demo`), and the tests that start the JVMs and check each moment.

It builds on the AgentSpaces 0.8.0 libraries `agentspaces-springai-agent`, `agentspaces-runtime`, `agentspaces-micronaut-langchain4j`, `agentspaces-clj`, `agentspaces-model-wire` and `agentspaces-observability`, with Micronaut 5.2.1.

## Where to read next

1. **[One agent, a whole fleet behind it](../docs/reports/model-desk/index.html)**: the report on this example, with the measurements.
2. **[The developer guide](https://badmonkey.ai/agentspaces/developer-guide.html)**: served agents, model cards, rules, warrants and the framework bridges.
3. **[The documents](docs/README.md)**: why a fleet, who does what, the graph, the four moments, approval by role, the measurements, and what the example found.

## License

Apache License 2.0, Copyright 2026 Bad Monkey, Inc. See [LICENSE](../LICENSE).
