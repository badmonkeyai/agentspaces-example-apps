# About agentspaces-springai-jev-eg

Written for: anyone new to this example who wants the whole story before reading the code.

A customer writes in. Claude Haiku drafts the reply on a peer that holds no API key, through
a model server that does. TypeSafe Jev judges the draft on a peer that holds the TypeSafe key:
a `Noul` for urgency, a `Choice` for the department, a `Score` for frustration, and a
`JevJudge` verdict on the reply. The judgment is a signed entry in a shared space. A draft that
fails comes back as a new ticket with the feedback, and whichever drafter is alive takes it. A
ticket Jev routes to billing is taken exactly once through an ordered log. A reduce keeps the
pass rate per department. Three judge peers each ask Jev one question and vote on whether a
very angry customer gets a person.

This is the example from the Spring blog post
[Spring AI and TypeSafe Jev: Fast, Cheap, Structured Decisions](https://spring.io/blog/2026/09/21/spring-ai-typesafe-structured-judgment)
uplifted onto AgentSpaces (first on 0.6.0, now built on 0.7.0): the same typed questions, run by a fleet of small Spring Boot
peers that share one `agentspaces:` configuration. It runs on a laptop with no keys.

`BLOG-DRAFT.md`, beside the README, is a draft post about this example for Spring developers.

## Where to go from here

- [Run the fleet](running.md): the demo, the test, and the live keys.
- [What is in the fleet](fleet.md): the nine peers, the ten agents, the spaces, and the flow of one ticket.
- [Where Spring AI and TypeSafe come in](spring-ai-and-typesafe.md): the fleet model client and the typed judge.
