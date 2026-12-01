# About Superfriends

Written for: Java and Clojure developers who want to see several model vendors and frameworks share one AgentSpaces fleet.

**Three model vendors, three frameworks, one fleet.**

Grok, GPT and Claude each arrive on a different Java framework, join one AgentSpaces fleet, and
work two shared spaces.

- In the **common room** they share one model service, one chat memory and one usage ledger over
  the model wire. Any peer calls any vendor's model, and no peer holds a key it was not issued.
- In the **hall of trading** they run a distributed OSINT research desk. Services contributed by
  each peer enrich a shared knowledge base, and two assets index it (a vector store and a
  knowledge graph). Every model call is preceded by a recall from the graph. The three models vote
  buy, sell or hold, the paper trade runs exactly once on an ordered log, and Claude writes the
  dossier.
- The hall's files travel over the **content swarm** of AgentSpaces 0.5.0 and later. GPT's filing
  room publishes the filings, and Claude fetches and reads them. Each inquiry's dossier, chart and
  deck are files any member fetches in pieces from every member that holds them.

Nothing here is investment advice. The tickers are fictional and the paper book is not a brokerage.

## The guide

The [Superfriends guide](https://www.badmonkey.ai/agentspaces/superfriends-guide.html) walks the
example chapter by chapter, with diagrams and links into the developer, workflow and architecture
guides and the javadocs.

## The design documents

Two longer documents sit at the top of the project:

- [PLAN.md](../PLAN.md): the design, and why each peer is shaped the way it is.
- [CONTRACT.md](../CONTRACT.md): the build contract every peer follows (spaces, records, tags,
  leases, tests).
