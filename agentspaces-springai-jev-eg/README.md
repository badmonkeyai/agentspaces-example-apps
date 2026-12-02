# agentspaces-springai-jev-eg: typed judgment on a fleet

A customer support desk on an AgentSpaces fleet, for Spring AI developers who want typed model judgments (TypeSafe Jev) shared as signed entries across small Spring Boot peers. Drafters write replies through a model server, a judge grades each draft, failed drafts come back as retries, billing cases are taken exactly once, and a council of three votes on escalation. Fixture models make it run on a laptop with no API keys.

## Quick start: run the support fleet

You need JDK 21 or newer and Maven; every dependency resolves from Maven Central. No API key: the fixture model drafts and the fixture Jev judges.

```
mvn -q verify             # the fleet test: nine peers on free ports, about 35 s on an idle laptop
mvn -q compile exec:java  # the demo: three tickets, the signed ledger and its timings; exits when done
```

The demo binds ports 7711 to 7719 and serves the console on `http://localhost:7595/` while it runs. [Run the fleet](docs/running.md) covers live Claude Haiku and TypeSafe keys and what the fixtures do.

## What it is

- Nine Spring Boot peers in one JVM, one `agentspaces:` configuration, ten agents of six classes.
- Drafters call Claude Haiku through `FleetChatModel`; only the model-server peer holds a model key.
- The judge asks Jev typed questions (`Noul`, `Choice`, `Score`, `JevJudge`) and writes a signed judgment; a failed draft returns as a retry ticket.
- A killed drafter's ticket comes back when its lease lapses; billing cases go through a Raft-ordered log; a reduce keeps quality per department.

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
<!-- in <dependencies>: agentspaces-spring-boot-starter, agentspaces-capabilities, agentspaces-console (versions from the BOM) -->
<dependency>
  <groupId>ai.badmonkey.agentspaces</groupId>
  <artifactId>agentspaces-springai</artifactId>
  <version>0.7.0</version>
</dependency>
```

Spring Boot 4.1.1, Spring AI 2.1.0-RC2 (`spring-ai-client-chat`, `spring-ai-starter-model-anthropic`), and `org.springaicommunity:spring-ai-starter-typesafe` with `typesafe-spring-ai` 0.1.0. [Key dependencies](docs/dependencies.md) has the version notes.

## Where to read next

1. **[The developer guide](https://www.badmonkey.ai/agentspaces/developer-guide.html)**: spaces, leases, votes, ordered takes, reduces, and the Spring Boot starter.
2. **[AgentSpaces](https://github.com/badmonkeyai/AgentSpaces)**: the core libraries, the protocol, and the numbered examples.
3. **[agentspaces-springai](https://github.com/badmonkeyai/agentspaces-springai)**: `FleetChatModel`, `ModelServer`, and `TakeLeaseAdvisor`, the Spring AI pieces this example runs on.
4. **[The experiment report](https://badmonkeyai.github.io/agentspaces-example-apps/springai-jev/)**: this example on AgentSpaces 0.7.0, keyless and fully live with Claude Haiku and Jev, written up with the numbers.
5. **[The documents](docs/README.md)**: the fleet, the requirement to test map, the measured numbers, and the notes, one topic per document.

## License

Apache License 2.0, Copyright 2026 Bad Monkey, Inc. See [LICENSE](LICENSE).
