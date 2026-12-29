# Limits, stated plainly

Written for: anyone deciding how far to trust the demo, or planning to build on it.

This document states the scope of the Superfriends demo: the paths that have run, the paths that are wired, and the
behaviour to know before building on it.

- **Live vendor paths.** The live paths (xAI through the OpenAI-compatible client, OpenAI,
  Anthropic) are wired, but a live run has not been recorded yet. The MCP server list in
  [PLAN.md](../PLAN.md) section 7.3 is a set of candidates to verify.
- **x-search with a key.** With `XAI_API_KEY` set, the x-search service asks X itself through
  Grok's Live Search (`grok/LiveSearch`: one chat call with the `x` source and citations on,
  exercised against a fake endpoint in `LiveSearchTest`). It writes one finding sourced by every
  post it cited. Without the key it serves the fixture posts.
- **The chair is rule-based.** The chair's gather phase follows a hand-written rule. Under
  `mvn -Pembabel` the planner module gains a second main, `EmbabelPlannerApp`, where Embabel's
  GOAP planner opens the inquiry, waits for the decision, commissions the dossier through the
  fleet's generated `report` action, and briefs a verdict. The generated fleet agent regrows as
  service cards arrive. See [the planner](planner-peer.md#embabel-in-the-chairs-seat).
- **Cards linger.** A stopped peer's card lingers for its 15-minute TTL.
- **Seed retries.** A peer that cannot reach its seed keeps retrying, backing off 5, 10, 20, then
  30 s. So the launch order no longer decides whether the
  fleet forms. The script still starts the planner first, so the demo's first inquiry does not
  wait on a retry.
- **Leased asset answers.** Asset answers are leased for the card's freshness window (5 s for the
  graph). A query asked before the knowledge arrived returns the earlier empty answer until it
  lapses.
- **The graph's cached classpath.** The graph peer's classpath is cached in `graph/.cpcache`. When
  the AgentSpaces libraries in `~/.m2` gain a dependency (a new module under `agentspaces-agent`,
  say), the cached classpath misses it. The graph peer then dies with a
  `ClassNotFoundException`, and the fleet scenario waits for cards that never arrive. Refresh the
  cache with `cd graph && clojure -Sforce -Spath > /dev/null`.
- **What a quorum proves.** A quorum proves that three analysts agreed, and nothing more.
- **Generated filings.** The filings in the swarm are generated from the fixtures
  (`FilingDocuments`). The exhibit is a daily record expanded from twenty closing prices, there to
  make each file several pieces long.
