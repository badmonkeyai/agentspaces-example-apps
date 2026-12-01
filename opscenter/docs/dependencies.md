# Dependencies

Written for: developers who copy this example's build into their own project.

`ai.badmonkey.agentspaces:agentspaces-dependencies:0.7.0` from Maven Central manages the
core artifacts and `embabel-agentspaces`. `agentspaces-springai:0.7.0` is on Central too,
pinned in the pom because the BOM does not manage it. No checkout of the core is needed.
Spring AI 2.1.0-RC2 and Jackson 2.21.7 are pinned in the pom, Jackson first so
its versions win. Spring Boot 4.1.1 and Embabel 1.5.2 are pinned in the `embabel` profile.

## The artifacts this example uses

All from Maven Central; the AgentSpaces versions come from the BOM except where noted.

| Artifact | What it gives the example |
|---|---|
| `ai.badmonkey.agentspaces:agentspaces-api`, `-common`, `-identity`, `-peering`, `-discovery`, `-space`, `-capabilities`, `-agent` | Layers 0 to 4: peers, spaces, the vote and the ordered log, and the annotation binder |
| `ai.badmonkey.agentspaces:agentspaces-console` | The fleet console the operator approves from |
| `ai.badmonkey.agentspaces:embabel-agentspaces` | The Embabel bridge; it reads Embabel's annotations reflectively, so it compiles without Embabel |
| `ai.badmonkey.agentspaces:agentspaces-springai:0.7.0` | `TakeLeaseAdvisor`, pinned because the BOM does not manage it |
| `org.springframework.ai:spring-ai-client-chat`, `spring-ai-openai` | `ChatClient` with structured output, and the OpenAI model for live runs (Spring AI BOM 2.1.0-RC2) |
| `com.fasterxml.jackson.core:jackson-databind` | Jackson 2.21.7, with the Jackson 3.1.7 BOM beside it |
| `com.embabel.agent:embabel-agent-starter:1.5.2` | Real Embabel and Spring Boot 4.1.1, under `-Pembabel` only |

Java 21 or newer; the pom compiles with `--release 21`.
