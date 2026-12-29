# The graph

This document draws the refund desk's graph: the steps one `ModelGraphAgent` drives for each case, from the screen to the finish.

```mermaid
flowchart LR
  screen["screen<br/>guardrail on the text"] -->|passed| lookup["lookup<br/>lookupOrder, a fleet tool"]
  screen -.->|screened| finish
  lookup --> remember["remember<br/>the order's facts"]
  remember --> investigate["investigate ⟲<br/>openTicket"]
  investigate --> prepare["prepare"]
  prepare --> review["review<br/>3 reviewers on 3 peers<br/>first 2 within 30 s"]
  review --> draft["draft<br/>from the order's facts"]
  draft --> check{"check<br/>the rule book"}
  check -->|admitted| settle
  check -->|needs a person| approve["approve ⏸<br/>a person, anywhere"]
  check -.->|refused| finish
  approve -->|approved| settle["settle ⟲<br/>issueRefund, gated"]
  settle --> finish["finish<br/>the reply"]
```

The model drives the two tool loops (⟲) and writes the reply. Everything that moves money is decided by data the
model cannot change: the order's facts, the rule book, and a person. `lookup` is the tools peer's `lookupOrder`
called as a graph node, and `remember` keeps its answer in the run's storage, so no amount ever passes through a model's
text. Every step is checkpointed into the fleet's `checkpoints` space.

Abridged from `ModelDesk.desk(...)`:

```java
var lookup = AgentNodes.subAgent("lookup", fleet.agent(LOOKUP_ORDER, LookupOrder.class, OrderFacts.class));
var review = AgentNodes.parallel("review", List.of(
        AgentNodes.subAgent(REVIEW_SPRING, fleet.agent(REVIEW_SPRING, ReviewAsk.class, Review.class)),
        AgentNodes.subAgent(REVIEW_LC4J, fleet.agent(REVIEW_LC4J, ReviewAsk.class, Review.class)),
        AgentNodes.subAgent(REVIEW_SLOW, fleet.agent(REVIEW_SLOW, ReviewAsk.class, Review.class))),
        SelectionPolicy.<Review>first(2).withTimeout(Duration.ofSeconds(30)), ModelDesk::verdict, Verdict.class);
var check = RuleNodes.check("check", Refund.class, group, r -> r);
var approve = RuleNodes.approve("approve", Refund.class); // the rule says who decides: a desk, or a role
```
