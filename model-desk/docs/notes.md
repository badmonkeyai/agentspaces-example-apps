# Security and what the example found

This document covers the security profile the model desk runs under and the library gaps that building it found and fixed.

## Security note

This example runs under `agentspaces.security.profile=dev-local`, so it starts offline with no key setup. Outside
`dev-local`, served agents need a group content key, so checkpoints are encrypted at rest and in flight. Warrants decide who may write a
`Refund` at all; `--approve-by-role` runs the demo with warrants on.

## What the example found

Building it found gaps in the libraries, now fixed in AgentSpaces 0.8.0:

- Micronaut bound the rule properties but installed no rule gate.
- A fleet model call's usage did not name the caller's run, so a killed run and a calm run could not be compared.
  `ModelRequest` now carries the run.
- A run resumed after an interrupt counted its later model calls under the answer's id, not the run's.
- A resumed step reused an earlier answer only from served agents; every worker now carries the call's step tags.
- Only the replica that asked watched for a rule's approval; if it left, the run waited forever.
- A call refused by the gate at the write was retried until its lease ended; it is now answered with `Refused`.
- The fleet usage meter and `agentspaces-observability` could not start together in one Spring app (a bean cycle).
  The observability module now hands its instrumentation to the fleet after startup, at the earliest lifecycle phase.

- Micronaut had no property to publish a LangChain4j model server's cards. It now has
  `agentspaces.micronaut.langchain4j.model-server.card.publish`, as Spring does.

- There was no typed step for a rule's approval, so the graph cast an interrupt. Now `RuleNodes.approve(name, type)`
  is that step, for both kinds of approver a rule can name: a desk, which receives the request and manages it (this
  demo's refund desk), or a role (`role:refund-lead`), whose holders approve, edit or perform the refund themselves,
  with no desk, quorum or ballot. An approver who edits the amount binds the
  approval to the edited refund, and the desk settles that amount (`RuleApproval.orDraft`).

And three things worth knowing when you write a graph like this:

- `SelectionPolicy.atLeast(2, 30 s)` waits for every branch or the window; `first(2).withTimeout(30 s)` goes on with
  the first two. The combiner's list keeps the branches' positions, with `null` for a branch that had not answered.
- A typed take (`@SpaceTake`) claims every entry of its type in its space, so two different reviewers taking the same
  type need two spaces.
- A kill between a model's answer and its checkpoint pays for that call again: the demo kills at a boundary where the
  run waits on its reviewers.
