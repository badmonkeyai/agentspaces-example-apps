# Who does what: four peers, three JVMs

This document names the model desk's peers and JVMs, the framework and job of each, the code behind them, and the commands each JVM answers.

```mermaid
flowchart TB
  subgraph JVM1["JVM 1 · Spring Boot"]
    A["desk-a<br/>the ModelGraphAgent"]
  end
  subgraph JVM2["JVM 2 · Spring Boot"]
    B["desk-b<br/>the same graph"]
    MS["models-spring<br/>Spring AI model server<br/>desk-model · reviewer-a"]
  end
  subgraph JVM3["JVM 3 · Micronaut · the seed"]
    ML["models-lc4j<br/>LangChain4j model server<br/>desk-model · reviewer-b"]
    T["tools in Clojure<br/>lookup · ticket · refund<br/>+ the rule gate"]
  end
  S[("the group's spaces<br/>desk · tools · reviews · model-requests<br/>checkpoints · constraints · usage")]
  subgraph PLAIN["plain peers · no framework"]
    C["customer"]
    D["refund desk<br/>(people)"]
    R["rules issuer"]
    SL["slow reviewer"]
    K["killer"]
  end
  A <--> S
  B <--> S
  MS <--> S
  ML <--> S
  T <--> S
  C <-.-> S
  D <-.-> S
  R <-.-> S
  SL <-.-> S
  K <-.-> S
```

Nobody calls anybody's API: every peer writes and takes typed entries in the group's spaces and finds the others by
their signed cards.

| JVM | Peer (port) | Framework | Job |
|---|---|---|---|
| 1, Spring Boot | `desk-a` (7721) | Spring AI Agent | **The desk**, replica a: the `ModelGraphAgent`, served on the fleet. Alone in its JVM because moment 1 kills it. |
| 2, Spring Boot | `desk-b` (7722) | Spring AI Agent | **The desk**, replica b: the same agent. |
| 2 | `models-spring` (7723) | Spring AI | The model server for `desk-model` and `reviewer-a`, with its model cards; **reviewer-spring**, a `ChatClient` agent served on the fleet. Leaves and rejoins in moment 2. |
| 3, Micronaut | `models-lc4j` (7724, the seed) | LangChain4j, Clojure | The model server for `desk-model` and `reviewer-b`, with its model cards; **reviewer-lc4j**; **the tools** in Clojure (`lookupOrder`, `openTicket`, `issueRefund`) with the rule gate on the refunds they write. |
| this one | plain peers (7725) | none | the customer, the refund desk (people), the rules issuer, a slow reviewer, and the killer |

Both desk replicas ask for the model by name (`desk-model`) through the fleet; neither has a model of its own. JVM 2
runs two peers, each its own Spring Boot application.

Code: the graph is [ModelDesk.java](../spring-desk/src/main/java/ai/badmonkey/agentspaces/examples/modeldesk/spring/ModelDesk.java),
the JVMs are [SpringDesk.java](../spring-desk/src/main/java/ai/badmonkey/agentspaces/examples/modeldesk/spring/SpringDesk.java)
and [MicronautDesk.java](../micronaut-desk/src/main/java/ai/badmonkey/agentspaces/examples/modeldesk/micronaut/MicronautDesk.java),
configured by [application.yml](../spring-desk/src/main/resources/application.yml),
[application-desk.yml](../spring-desk/src/main/resources/application-desk.yml),
[application-models.yml](../spring-desk/src/main/resources/application-models.yml) and the Micronaut
[application.yml](../micronaut-desk/src/main/resources/application.yml),
the tools are [tools.clj](../micronaut-desk/src/main/clojure/modeldesk/tools.clj), the records are
[Desk.java](../wire/src/main/java/ai/badmonkey/agentspaces/examples/modeldesk/wire/Desk.java), and the scripted models
share [Script.java](../wire/src/main/java/ai/badmonkey/agentspaces/examples/modeldesk/wire/Script.java).

## The control line

Each JVM answers commands on its stdin ([Control.java](../spring-desk/src/main/java/ai/badmonkey/agentspaces/examples/modeldesk/spring/Control.java)
in each desk module), which is how the demo and the tests drive it: `leave` and `rejoin` (the model
server), `desk-leave` and `desk-rejoin` (the desk replica), `rules` (the rule book versions its gate holds) and
`refusals` (what the desk's rules feature and guardrails refused) and `steps <run>` (the run tree: each node, model
call and tool call of a run with its graph path, from the desk's `agentspaces.agent.step` observations).
