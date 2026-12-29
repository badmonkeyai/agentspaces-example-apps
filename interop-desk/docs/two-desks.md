# Two desks, one job

This document shows the same desk written two ways with Spring AI Agent, a four-line `AbstractAgent` and a checkpointed `GraphAgent`, and compares them.

Spring AI Agent lets you write the same desk two ways, and the example serves both, side by side, in the `desk` space.
Same agents, same four steps, same answer; ask either with `./run-demo.sh` (the graph) or `./run-demo.sh --simple`.

**The four-line desk**, `SimpleDesk`, an `AbstractAgent` served as `interop-desk-simple`. One framework per line
([SpringDesk.java](../spring-desk/src/main/java/ai/badmonkey/agentspaces/examples/interop/spring/SpringDesk.java),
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
([SpringDesk.java](../spring-desk/src/main/java/ai/badmonkey/agentspaces/examples/interop/spring/SpringDesk.java),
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
