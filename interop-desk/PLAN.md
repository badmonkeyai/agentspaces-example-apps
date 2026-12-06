# Interop desk: the plan

One support case, answered by six frameworks in two JVMs, all members of one AgentSpaces group. The point is the
interoperability, not the desk: each framework does one small, real job, and the conversation they share is one log
every one of them reads and writes. Later this becomes a report page on how AgentSpaces makes the frameworks
interoperate.

## The case

A customer writes: *"I was charged twice for order A-100. My card is 4111 1111 1111 1111; email me at ana@example.com."*
The desk answers in one conversation (session `case-<id>`), and every turn, from every framework, lands in the fleet's
session log.

## Who does what

| JVM | Framework | Job | AgentSpaces feature it shows |
|---|---|---|---|
| 1 (Spring Boot) | Spring AI Agent | **The desk**: a served agent (classify, answer, consult, guard) that owns the case's conversation | served agents, fleet agents, session memory, checkpoints |
| 1 | Embabel | **The classifier**: an `@Action` that names the case's topic (billing, delivery, account), called by the desk over the fleet | Embabel actions served on the fleet, in the same process as Spring AI Agent |
| 1 | LangChain4j | **The specialist**: continues the same conversation with a second turn, reading the desk's turns from the session log | the shared session log across frameworks |
| 1 | Spring AI | **The model**: a scripted model server that publishes a `ModelCard`; the desk, Embabel and LangChain4j look the model up by it; its answers carry reasoning signed by the provider | model cards in discovery, the fleet model service, W2 message parts |
| 2 (Micronaut) | Micronaut | **The history**: `GET /cases/{id}/history`, the conversation as LangChain4j memory reads it | Micronaut wiring over the session log |
| 2 | Groovy | **The topic cloud**: counts the words used across every conversation in the log, `GET /topics` | Groovy's `Sessions` wrapper, no model framework |
| 2 | Clojure | **The guardrail**: screens each draft answer before the desk sends it: redacts card numbers and emails, refuses a promise ("guarantee"), notes how many earlier turns it read | a Clojure function served as a fleet agent; `agentspaces.sessions` over the same log |

## One case, step by step

1. The test (or `run-demo.sh`) writes an `Ask(caseId, customer, text)` to the `desk` space, tagged `aspace.session=case-<id>`.
2. The **desk** (Spring AI Agent) takes it and runs four steps:
   - `classify`: calls the **Embabel** classifier through a fleet agent: `Topic(caseId, topic)`;
   - `answer`: one chat turn through the fleet model, with the fleet's session advisors on the case's session (turns 1
     and 2, written when the turn is made; see the README on why not `SessionFeature`);
   - `consult`: calls the **LangChain4j** specialist through a fleet agent; it reads the conversation from the log and adds its own turn (turns 3 and 4);
   - `guard`: calls the **Clojure** guardrail in the other JVM with the draft answer: `Verdict(caseId, text, action, note)`;
   - writes `Answer(caseId, topic, text, verdict)`.
3. **Micronaut** serves the conversation's history; **Groovy** keeps the topic cloud current.

## Modules (a standalone Maven project, like `superfriends`)

- `wire`: the records (`Ask`, `Topic`, `Consult`, `Advice`, `Draft`, `Verdict`, `Answer`, `TopicCloud`).
- `spring-desk`: JVM 1.
- `micronaut-desk`: JVM 2 (Java + `src/main/groovy` + `src/main/clojure`).
- `fleet-test`: starts both JVMs and checks one case end to end.
- `run-demo.sh`: the same by hand.

## Rules

Scripted models only (no key, no token); minimal code per framework; no change to any library unless the example finds
a gap, which is then written down as a question rather than worked around.
