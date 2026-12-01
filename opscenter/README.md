# opscenter: an autonomous operations center

An incident response desk on an AgentSpaces fleet, for Java developers who want to see leased work, crash recovery, a quorum vote, human approval, and an exactly-once action in one runnable project. Twelve peers work two incidents on Spring AI (and, under a profile, Embabel), with scripted models, so it runs on a laptop with no API keys.

## Quick start: run the operations center

You need JDK 21 or newer and Maven. No API key: the agents answer from scripted models. The peers use ports 7800 to 7811 and the console 7820; if another program holds them, set `OPSCENTER_BASE_PORT` or `OPSCENTER_CONSOLE_PORT`.

```
./run-demo.sh                     # scripted models, simulated operator, exits when both incidents close
./run-demo.sh --watch             # the same, then keeps the fleet and the console up
mvn -q test                       # five scripted-model checks and two fleet tests on free ports
```

With `--watch`, browse the console at `http://localhost:7820/` (operator token `opscenter-operator`). Its Incidents panel shows each incident from open to `closed: remediated` or `closed: rejected`. [Run the operations center](docs/running.md) covers approving from the console yourself and live models.

## What it is

- Twelve peers in one JVM, one group, six spaces: triage, staff, a risk panel of three judges, three executors, a console, and a planner.
- A triage worker dies mid-job; its leased incident comes back and the other worker finishes it.
- Three judges vote through a quorum; a person approves only what the quorum approved, and the remediation runs exactly once through a Raft-ordered log.
- Spring AI `ChatClient` with structured output on every model worker; an Embabel GOAP planner reaches the fleet's agents as actions (`-Pembabel`).

## Add it to your build

The example imports the AgentSpaces BOM from Maven Central and pins `agentspaces-springai`, which the BOM does not manage:

```xml
<dependency>
  <groupId>ai.badmonkey.agentspaces</groupId>
  <artifactId>agentspaces-dependencies</artifactId>
  <version>0.7.0</version>
  <type>pom</type>
  <scope>import</scope>
</dependency>
<!-- in <dependencies>: agentspaces-api, -space, -capabilities, -agent, -console, embabel-agentspaces (versions from the BOM) -->
<dependency>
  <groupId>ai.badmonkey.agentspaces</groupId>
  <artifactId>agentspaces-springai</artifactId>
  <version>0.7.0</version>
</dependency>
```

Spring AI 2.1.0-RC2 (`spring-ai-client-chat`, `spring-ai-openai`), Jackson 2.21.7, and, under `-Pembabel`, Embabel 1.5.2 on Spring Boot 4.1.1. [Dependencies](docs/dependencies.md) lists every artifact and why it is there.

## Where to read next

1. **[The developer guide](https://www.badmonkey.ai/agentspaces/developer-guide.html)**: spaces, leases, votes, ordered takes, and the agent annotations this example uses.
2. **[AgentSpaces](https://github.com/badmonkeyai/AgentSpaces)**: the core libraries, the protocol, and the numbered examples this one builds on.
3. **[agentspaces-springai](https://github.com/badmonkeyai/agentspaces-springai)**: the Spring AI integration that renews a worker's take lease on every model round trip.
4. **[The documents](docs/README.md)**: the fleet, the Spring AI and Embabel wiring, the dependencies, and the limits, one topic per document.

## License

Apache License 2.0, Copyright 2026 Bad Monkey, Inc. See [LICENSE](LICENSE).
