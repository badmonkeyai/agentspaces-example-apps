# Who does what

This document names the six frameworks in the interop desk's two JVMs, the job and the code of each, and follows one case through them.

| JVM | Framework | Job | Code |
|---|---|---|---|
| 1, Spring Boot | Spring AI Agent | **The desk**, twice: a served `GraphAgent` (`intake -> classify -> answer -> consult -> prepare-draft -> guard -> finish`) that checkpoints each step and calls the other agents as `subAgent` nodes, and the same desk in four lines, an `AbstractAgent` served beside it as `interop-desk-simple` | [SpringDesk.java](../spring-desk/src/main/java/ai/badmonkey/agentspaces/examples/interop/spring/SpringDesk.java), `desk(...)` and `SimpleDesk` |
| 1 | Embabel | **The classifier**: an `@Action` that names the topic (billing, delivery, account) | `SpringDesk.TopicClassifier` |
| 1 | LangChain4j | **The specialist**: an AI service whose chat memory is the fleet's session log, so it reads the desk's turns and adds its own | `SpringDesk.Specialist` |
| 1 | Spring AI | **The model**: a scripted model served on the fleet, with a `ModelCard` the other agents look it up by; its answers carry reasoning signed by the provider | [DeskModel.java](../spring-desk/src/main/java/ai/badmonkey/agentspaces/examples/interop/spring/DeskModel.java) |
| 2, Micronaut | Micronaut | **The history**: `GET /cases/{id}/history`, the conversation as LangChain4j memory reads it | [HistoryController.java](../micronaut-desk/src/main/java/ai/badmonkey/agentspaces/examples/interop/micronaut/HistoryController.java) |
| 2 | Groovy | **The topic cloud**: `GET /topics`, the words used across every conversation in the log | [TopicCounter.groovy](../micronaut-desk/src/main/groovy/ai/badmonkey/agentspaces/examples/interop/micronaut/TopicCounter.groovy) |
| 2 | Clojure | **The guardrail**: screens the draft answer. It refuses a promise, redacts card numbers and emails, and reads the case's turns from the log | [guard.clj](../micronaut-desk/src/main/clojure/interop/guard.clj), served by [Guardrail.java](../micronaut-desk/src/main/java/ai/badmonkey/agentspaces/examples/interop/micronaut/Guardrail.java) |

A plain peer, the [Customer](../fleet-test/src/main/java/ai/badmonkey/agentspaces/examples/interop/customer/Customer.java),
asks the question. It uses no framework.

## One case, step by step

1. The customer calls the desk as a fleet agent in the session `case-A-100`.
2. The desk (Spring AI Agent, JVM 1) runs four steps; both versions of the desk ([Two desks, one job](two-desks.md)) run the same four:
   1. **classify**: it calls the Embabel classifier as a fleet agent and gets `Topic(billing)`.
   2. **answer**: it makes one chat turn on the fleet model, in the case's session. The question and the answer are
      turns 1 and 2 of the log, and the answer keeps the model's signed reasoning.
   3. **consult**: it calls the LangChain4j specialist as a fleet agent. The specialist loads the case's memory from the
      log ("I read the 2 earlier turns") and adds turns 3 and 4.
   4. **guard**: it calls the Clojure guardrail in JVM 2 with the draft. The guardrail reads the same log ("screened
      against 4 turns") and redacts the card and the email.
3. Micronaut serves the four turns with the reasoning and its signature. Groovy counts the words.

No framework calls another framework's API. Each one writes and takes typed entries (`Ask`, `Classify`, `Draft`,
`Verdict` in [Desk.java](../wire/src/main/java/ai/badmonkey/agentspaces/examples/interop/wire/Desk.java)) and reads one
session log in the `conversations` space. The JVMs find each other through the group's seed and its cards.
