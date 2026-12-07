# Interop desk: six frameworks, two JVMs, one conversation

**An AgentSpaces example for Java developers**, from Bad Monkey AI. One support case is answered by six frameworks in
two JVMs. Each framework does one small job. All of them are members of one AgentSpaces group, call each other as fleet
agents, and read and write one conversation in the fleet's session log. This is a minimal use case, not an application:
the point is the interoperability, not the desk. It runs offline on a scripted model, with no API keys and no tokens.
The post about it, with thanks to the frameworks' teams: [Six frameworks, one conversation](../docs/reports/interop-desk/index.html).

## Quick start

You need JDK 21 (or newer) and Maven 3.9, with the AgentSpaces 0.8.0-SNAPSHOT libraries in `~/.m2` (Java, Spring AI, LangChain4j,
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

## Who does what

| JVM | Framework | Job | Code |
|---|---|---|---|
| 1, Spring Boot | Spring AI Agent | **The desk**, twice: a served `GraphAgent` (`intake -> classify -> answer -> consult -> prepare-draft -> guard -> finish`) that checkpoints each step and calls the other agents as `subAgent` nodes, and the same desk in four lines, an `AbstractAgent` served beside it as `interop-desk-simple` | [SpringDesk.java](spring-desk/src/main/java/ai/badmonkey/agentspaces/examples/interop/spring/SpringDesk.java), `desk(...)` and `SimpleDesk` |
| 1 | Embabel | **The classifier**: an `@Action` that names the topic (billing, delivery, account) | `SpringDesk.TopicClassifier` |
| 1 | LangChain4j | **The specialist**: an AI service whose chat memory is the fleet's session log, so it reads the desk's turns and adds its own | `SpringDesk.Specialist` |
| 1 | Spring AI | **The model**: a scripted model served on the fleet, with a `ModelCard` the other agents look it up by; its answers carry reasoning signed by the provider | [DeskModel.java](spring-desk/src/main/java/ai/badmonkey/agentspaces/examples/interop/spring/DeskModel.java) |
| 2, Micronaut | Micronaut | **The history**: `GET /cases/{id}/history`, the conversation as LangChain4j memory reads it | [HistoryController.java](micronaut-desk/src/main/java/ai/badmonkey/agentspaces/examples/interop/micronaut/HistoryController.java) |
| 2 | Groovy | **The topic cloud**: `GET /topics`, the words used across every conversation in the log | [TopicCounter.groovy](micronaut-desk/src/main/groovy/ai/badmonkey/agentspaces/examples/interop/micronaut/TopicCounter.groovy) |
| 2 | Clojure | **The guardrail**: screens the draft answer. It refuses a promise, redacts card numbers and emails, and reads the case's turns from the log | [guard.clj](micronaut-desk/src/main/clojure/interop/guard.clj), served by [Guardrail.java](micronaut-desk/src/main/java/ai/badmonkey/agentspaces/examples/interop/micronaut/Guardrail.java) |

A plain peer, the [Customer](fleet-test/src/main/java/ai/badmonkey/agentspaces/examples/interop/customer/Customer.java),
asks the question. It uses no framework.

## One case, step by step

1. The customer calls the desk as a fleet agent in the session `case-A-100`.
2. The desk (Spring AI Agent, JVM 1) runs four steps; both versions of the desk (next section) run the same four:
   1. **classify**: it calls the Embabel classifier as a fleet agent and gets `Topic(billing)`.
   2. **answer**: it makes one chat turn on the fleet model, in the case's session. The question and the answer are
      turns 1 and 2 of the log, and the answer keeps the model's signed reasoning.
   3. **consult**: it calls the LangChain4j specialist as a fleet agent. The specialist loads the case's memory from the
      log ("I read the 2 earlier turns") and adds turns 3 and 4.
   4. **guard**: it calls the Clojure guardrail in JVM 2 with the draft. The guardrail reads the same log ("screened
      against 4 turns") and redacts the card and the email.
3. Micronaut serves the four turns with the reasoning and its signature. Groovy counts the words.

No framework calls another framework's API. Each one writes and takes typed entries (`Ask`, `Classify`, `Draft`,
`Verdict` in [Desk.java](wire/src/main/java/ai/badmonkey/agentspaces/examples/interop/wire/Desk.java)) and reads one
session log in the `conversations` space. The JVMs find each other through the group's seed and its cards.

## Two desks, one job

Spring AI Agent lets you write the same desk two ways, and the example serves both, side by side, in the `desk` space.
Same agents, same four steps, same answer; ask either with `./run-demo.sh` (the graph) or `./run-demo.sh --simple`.

**The four-line desk**, `SimpleDesk`, an `AbstractAgent` served as `interop-desk-simple`. One framework per line
([SpringDesk.java](spring-desk/src/main/java/ai/badmonkey/agentspaces/examples/interop/spring/SpringDesk.java),
`SimpleDesk.execute`; abridged):

```java
String topic = classifier.result(new Classify(caseId, text)).output().topic();      // Embabel
String reply = chat.prompt().user(text)                                             // Spring AI
        .advisors(a -> a.param(SESSION_ID_CONTEXT_KEY, session)).call().content();
String advice = specialist.result(new Consult(caseId, session, question))           // LangChain4j
        .output().text();
Verdict verdict = guardrail.result(new Draft(caseId, session, reply + " " + advice, 4)) // Clojure, JVM 2
        .output();
```

**The graph desk**, a `GraphAgent` served as `interop-desk`. The same steps as a graph; each call to another framework
is a sub-agent step, and Spring AI Agent checkpoints after every step
([SpringDesk.java](spring-desk/src/main/java/ai/badmonkey/agentspaces/examples/interop/spring/SpringDesk.java),
`desk(...)`; abridged):

```java
var classify = AgentNodes.subAgent("classify", classifier);   // Embabel
var consult  = AgentNodes.subAgent("consult", specialist);    // LangChain4j
var guard    = AgentNodes.subAgent("guard", guardrail);       // Clojure, JVM 2

g.edge(g.start, intake);
g.edge(intake, classify);
g.edge(classify, answer);        // answer: the desk's Spring AI chat turn
g.edge(answer, consult);
g.edge(consult, prepareDraft);
g.edge(prepareDraft, guard);
g.edge(guard, finish);
g.edge(finish, g.end);
```

| | Four-line desk (`interop-desk-simple`) | Graph desk (`interop-desk`) |
|---|---|---|
| Written as | `AbstractAgent.execute`, four calls | `GraphAgent`, seven steps |
| A replica dies mid-case | Another replica starts the case again | Another replica resumes after the last finished step (the fleet test kills one to check) |
| Read it when | you want to see the interop at a glance | you want checkpoints, sub-agent steps and failover |

## The model card

Only the model server's configuration names `desk-model`. With `agentspaces.springai.model-server.card.publish=true`,
`ModelCards.Publisher` in `agentspaces-springai-core` publishes a signed `ModelCard` for it (task `chat`, itself as the
server) to the group's discovery and refreshes it before its lease runs out. Every caller resolves an authorized card
(permitted `Authorizer.Operation.MODEL_SERVE` for both issuer and server) via `ModelCards.resolve(...)`:

- the desk passes the card's model on its Spring AI request;
- Embabel's LLM is named by its role (`fleet`), reuses the auto-configured `fleetChatModel` bean, and resolves the card
  lazily in its `FleetChatOptions` converter, since Embabel otherwise names its LLM on each request;
- the LangChain4j specialist builds its fleet chat model from the card on its first consultation, with `TakeLeaseListener`
  and a managed `FleetScheduler`.

The fleet test checks that the card reaches the customer's peer in another process, exercises billing, delivery, refusal,
pass, custom `aspace.session` propagation, reactive `TopicCloud` publication, and cross-replica checkpoint failover.

## Security note

This example runs under `agentspaces.security.profile=dev-local` and binds Micronaut HTTP to `127.0.0.1` so it starts
offline with zero key setup. Outside `dev-local`, `ServedAgents` requires a group content key
(`agentspaces.groups[0].content-key`, SRAD `SAA-K-08`) so checkpoints and session logs are encrypted at rest and in
flight.

## What the example found

- **Spring AI Agent's `SessionFeature` writes a run's turns only when the run ends.** It appends the run's conversation
  after the turns already in the session, and it fails only when the session holds more turns than the run's own
  conversation. In this desk, the specialist writes 2 turns during the run and the desk's own conversation also holds 2,
  so the check passes and the desk's turns are dropped without a warning. The desk therefore serves with
  `session=none` and writes its turn as it makes it, through the fleet's session advisors
  (`FleetSessionAdvisors`, `ChatMemory.CONVERSATION_ID` set to the case's session). A served agent that shares its
  session with other writers during a run needs this, or a `SessionFeature` that appends by turn rather than by count.
- **With session memory on and no `SessionService` bean, served agents run without session memory and nothing is
  logged.** The autoconfiguration warns for two or more beans, and for a missing `spring-ai-agent-session`, but not
  for none.
- **The guardrail screens what the desk sends, not what the log keeps.** The log holds the customer's card and email as
  they were written, and so does the desk's own turn. A deployment that must not store them screens before the write,
  or keeps the `conversations` space on peers allowed to hold them.

## Modules

- `wire`: the records and names every JVM shares.
- `spring-desk`: JVM 1.
- `micronaut-desk`: JVM 2, with Java, `src/main/groovy` and `src/main/clojure`.
- `fleet-test`: the customer, and the test that starts both JVMs and checks one case end to end.
