# Superfriends: three model vendors, three frameworks, one fleet

A plan written 2026-10-10 and built the same day. Status: phases 1 to 8 of §13 are built and green
(every module's level-0 tests, and the six-JVM fleet scenario in `fleet-test/`); phase 9 (live keys and
verified MCP servers) is wired but unexercised, since no vendor or MCP key was available on the build
machine; phase 10's README is in place. The Embabel GOAP profile
for the chair (§8) is built under `planner/` with `-Pembabel`: a local `@Agent` opens the inquiry, awaits
the decision, commissions the dossier through the fleet's generated `report` action and briefs a verdict,
and the generated fleet agent regrows as cards arrive (see planner/README.md). Where the build departed from the
sections below, §3 says so. `CONTRACT.md` is the build contract the peers follow and `README.md` is how to
run it.

Grok, GPT and Claude each arrive on a different Java framework, join the same peer-to-peer
fleet, and work two shared AgentSpaces. In the first, **the common room**, they share one
model service, one conversation memory and one usage ledger through
`agentspaces-model-wire`, so any peer can call any vendor's model and any peer can resume
any other's conversation. In the second, **the hall of trading**, they run a distributed
OSINT research desk: microservices contributed by each peer (sentiment, X search, filings,
entity lookup, chart building, report writing) enrich a shared knowledge base, Embabel's
planner composes those services into inquiries it did not know how to run until the
services appeared, the three models vote on buy, sell or hold, and the paper trade runs
exactly once on the ordered log. Two peers hold the knowledge as **assets** rather than as
agents: a vector store on the Spring peer and a knowledge graph on a Clojure peer that
subscribes to the hall, assembles every finding into a Datalog graph, and answers queries
so the fleet asks what it already knows before it asks a model.

The point is not scale. The point is a research tool that is a fabric of small services,
where a new service plugged into the fabric is discovered, planned around and used within
seconds, and where every fact, vote and trade is a signed entry that anyone can replay.

---

## 1. Goals and non-goals

**Goals.**

1. Three peers, three frameworks, three vendors, one group:

   | Peer | Framework | Library | Vendor and model | Holds the key for |
   |---|---|---|---|---|
   | `grok` | plain Java on `agentspaces-runtime` | `agentspaces-langchain4j` | xAI, Grok 4 | `XAI_API_KEY` |
   | `gpt` | Spring Boot 4.1 | `agentspaces-springai` | OpenAI, GPT-5 | `OPENAI_API_KEY` |
   | `claude` | Micronaut 5.2 | `agentspaces-micronaut-langchain4j` + `-mcp` | Anthropic, Claude Opus | `ANTHROPIC_API_KEY` |
   | `graph` | Clojure (deps.edn) | `agentspaces-clj` + `agentspaces-connect-core` | none; DataScript in process | nothing |

   Each vendor peer holds exactly one vendor key. No peer ever sees another's. The `graph`
   peer holds no key and runs no model: it is in the hall only as an asset.
2. The common room (§4): shared model service, shared chat memory, shared usage, over the
   model wire, proven by a round robin where each framework calls each vendor.
3. The hall of trading (§5 to §9): a knowledge base in a space, services that enrich it,
   two assets over it (a vector store and a knowledge graph), RAG and recall over both, a
   planner that composes the services, a quorum that decides, a ledger that records, and a
   report at the end.
4. Live discovery of a new service (§7): start a fourth peer offering `search`, watch the
   planner's action set grow, watch a running inquiry use it.
5. Runs on a laptop with no keys at all (§11): scripted models, canned service answers,
   deterministic tests. Keys turn pieces live one at a time.

**Non-goals.**

1. Real money. The hall paper-trades; the only external call is a research API.
2. Alpha. The decisions are the fleet's demonstration of a decision process, not advice.
3. Dozens of agents. Three to five peers, a dozen agents, two groups of spaces.
4. A new framework feature. Every mechanism below is shipped in 0.2.0 or built for 0.3.0;
   where the plan leans on a 0.3.0 verb it says so, and §12 names the fallback.

---

## 2. The cast

Each vendor contributes what it is good at, and each framework shows the library made for
it. Specialization by strength is also what makes the vote interesting: three different
models, three different evidence bases, one tally.

| Peer | Persona | Services it contributes to the hall | Why this vendor |
|---|---|---|---|
| `grok` | **The Street**: fast, social, current | `x-search` (posts, cashtags, accounts on X), `social-sentiment` (score a batch of posts), `buzz` (volume and velocity of mentions) | Grok's native reach into X, Live Search |
| `gpt` | **The Analyst**: numbers, filings, structure | `filings` (EDGAR 10-K/10-Q/8-K sections), `fundamentals` (ratios from a market-data MCP), `options-chain` (IV, open interest, unusual activity), `chart` (render a figure) | Spring AI structured output, the vector store as a shared asset, tool loops over MCP |
| `claude` | **The Librarian**: long documents, entity graphs, the write-up | `entity-lookup` (people, places, things: Wikidata, OpenCorporates, sanctions lists), `document-digest` (read a long PDF or transcript into claims), `report` (write the dossier), `deck` (build the slides) | Claude's long context and document reading; Micronaut's MCP import makes outside servers into fleet agents |
| `planner` | **The Chair**: asks questions, keeps the agenda | Embabel GOAP over the fleet's cards; opens inquiries; chairs the vote | Embabel on Spring, bridged by `embabel-agentspaces` |
| `search` (joins late) | **The Newcomer** | `web-search` (Brave or Tavily through MCP) | Proves a service added to the fabric is picked up by a running planner |
| `graph` | **The Archivist**: remembers everything, says nothing unasked | the `graph` asset: a knowledge graph assembled from every record in the hall, queried through the data-query capability (§6.3) | A peer that is an asset and not an agent: no card actions, no take loop, no vote; subscribes, transacts, answers |

The `planner` is a fourth JVM in the demo. It can share the `gpt` process in a
single-machine run, since both are Spring Boot. The fleet console rides on whichever peer is
convenient, `planner` by default.

---

## 3. Layout

A standalone Maven multi-module project outside the core reactor, like
`examples/opscenter`, on the published 0.2.0 artifacts and, for the 0.3.0 verbs, the local
repository.

```
examples/superfriends/
  PLAN.md                 this document
  CONTRACT.md             what every peer agrees on: group, spaces, ports, records, tags, flows (the build spec)
  README.md               how to run it, what you see
  pom.xml                 aggregator only; every module manages its own dependencies
  run-demo.sh             brings the peers up in order, opens an inquiry, prints the dossier; --watch, --join-search
  wire/                   the hall's records and the Hall constants (no dependencies; every peer loads these classes)
  common/                 shared helpers: level-0 fixtures and the scripted model, tags, the desk rendezvous,
                          the asset clients (graph and vectors), the recall context and coverage check
  grok/                   plain Java: FleetRuntime + LangChain4j + xAI (The Street)
  gpt/                    Spring Boot: starter + agentspaces-springai + OpenAI + the vector asset (The Analyst)
  claude/                 Micronaut: agentspaces-micronaut-langchain4j + -mcp + Anthropic (The Librarian)
  planner/                Spring Boot: the chair, join, vote, estimate, decision, desk, position book, console
  search/                 plain Java: the late-joining web-search peer (The Newcomer)
  graph/                  Clojure deps.edn: the knowledge-graph asset on agentspaces-clj + DataScript (The Archivist)
  fleet-test/             every peer as its own JVM, driven by an observer; plus `Inquire`, the demo's inquirer
```

One deviation from the sections below, recorded here: the ordered-log quorum for `orders` is
formed at run time by a rendezvous on the desk volunteers' cards (`common/Rendezvous`) rather than
from a configured member list, since peer ids are not known before a process starts. The `tasks`
space is AUCTION as planned, with one bid function per peer (`common/Bids`) and a 1000 ms settle
window, which the build found necessary: with the 200 ms window and a 250 ms gossip tick, two peers
offering one service both ran it.

The wire module is the one rule every peer obeys: a space names an entry type by its fully
qualified class, so a record a Micronaut peer writes is readable by a Spring peer only if
both load the same class. `superfriends-wire` is that class set. It is for the hall what
`agentspaces-model-wire` is for the common room.

Ports, chosen clear of opscenter (7591) and example 18 (7711 to 7713):

| Peer | Peering (TCP) | HTTP |
|---|---|---|
| `planner` | 7801 | 7890 (console) |
| `gpt` | 7802 | 7891 (Spring MCP server, optional) |
| `claude` | 7803 | 7892 (Micronaut MCP server, optional) |
| `grok` | 7804 | none |
| `search` | 7805 | none |
| `graph` | 7806 | 7893 (optional read-only query endpoint for a browser, not used by the fleet) |

---

## 4. The first space: the common room

One group, `superfriends`, founded by `planner`. The common-room spaces are the ones the
Spring AI and LangChain4j bridges already know how to use:

| Space | Strategy | Who writes | Who reads |
|---|---|---|---|
| `model-requests` | LEASE_RACE | any peer's `FleetChatModel` | the three `ModelServer`s, each taking only the model names it serves |
| `conversations` | LEASE_RACE | each framework's chat memory store | any peer resuming a conversation |
| `usage` | LEASE_RACE | each peer's usage sink | the console's usage panel |

**Shared LLM usage.** Each vendor peer enables the model server for its own models and the
model client for everyone else's:

```yaml
# grok (agentspaces.yaml, read by FleetRuntime)
agentspaces:
  langchain4j:
    model-server: { enabled: true, models: [grok-4] }
    model-client: { enabled: true }
    memory: { enabled: true, conversation-id: explicit }
    usage: { enabled: true }
```

```yaml
# gpt (application.yaml)
agentspaces:
  springai:
    model-server: { enabled: true, models: [gpt-5, gpt-5-mini] }
    model-client: { enabled: true }
    memory: { enabled: true, conversation-id: explicit }
    usage: { enabled: true }
```

```yaml
# claude (application.yaml)
agentspaces:
  micronaut:
    langchain4j:
      model-server: { enabled: true, models: [claude-opus-4-6, claude-sonnet-4-6] }
      model-client: { enabled: true }
      memory: { enabled: true, conversation-id: explicit }
      usage: { enabled: true }
```

The request routes by model name (`ModelRequestRouter` default), so a `FleetChatModel` on
`grok` asked for `gpt-5` writes a `ModelRequest` that only the `gpt` peer's server takes.
Authorization: each server peer is granted `MODEL_SERVE` for its own model names and nothing
else, so a response for `gpt-5` signed by `claude` is refused by the caller.

**Shared chat.** One conversation id per inquiry (`conversation-id: explicit`, the id is the
inquiry id). The `ConversationSnapshot` a LangChain4j store writes on `grok` is read back by
the Spring AI repository on `gpt`, because both are the model wire's record. A worker that
dies mid-inquiry is replaced by a worker on another framework that picks up the same
conversation. The fleet test kills `grok` between two turns and finishes the conversation on
`claude`.

**Shared context.** The three peers share more than memory: the hall's knowledge base (§6)
is the context every model call is grounded in, and the RAG advisor on each peer reads the
same space.

**Shared usage.** Every peer's usage sink feeds the push-sum epoch and writes leased
`ModelUsage` entries; the console's usage panel on `planner` shows one table with three
vendors in it. The push-sum total is the live estimate; the entries are the audit.

**The proof: the round robin.** A test agent on each peer asks every model in the catalogue
the same question and checks the answer carries the vendor's attestation. Nine calls, three
frameworks, three vendors, zero shared keys. Then a vendor peer is closed with a request in
flight and the request reappears for the next attempt, which a different server takes if
the model is served twice (`gpt-5-mini` is also served by `planner` under `-Plive` for
exactly this).

---

## 5. The second space: the hall of trading

### 5.1 What the hall does

An **inquiry** is a question about a ticker, a company, a person or an event: "What is the
market saying about ACME ahead of Thursday's earnings, and should we hold the call spread?"
The hall answers it by:

1. **Planning**: Embabel's GOAP planner looks at the services the fleet currently
   advertises and plans a path from the inquiry to a dossier (§8).
2. **Gathering**: each planned step is a leased task in a space; the peer that offers the
   service takes it, calls its model or its MCP tool, and writes a **finding** (§6).
3. **Enriching**: findings land in the knowledge base, are embedded by the vector asset
   and transacted into the graph asset, and become retrievable context for every later
   model call, including those of other vendors (§6.3, §6.4). Before any model call, the
   caller asks the graph what is already known (§6.5).
4. **Sensing**: sentiment scores feed a push-sum average that settles fleet-wide; the chair
   reacts once when it has (§9.2).
5. **Deciding**: the chair puts a motion, each vendor's model casts one signed ballot with
   a rationale, the quorum decides (§9.1).
6. **Acting**: the decision becomes a paper-trade order on the ordered log, executed exactly
   once (§9.3).
7. **Reporting**: Claude's `report` service writes the dossier from the knowledge base; the
   `deck` service builds the slides; both land as content-addressed entries (§10).

### 5.2 Spaces

| Space | Strategy | What lives there | Lease discipline |
|---|---|---|---|
| `inquiries` | LEASE_RACE | `Inquiry`, the question and its budget | 1 h; the inquiry's lease is its deadline |
| `tasks` | AUCTION | `ServiceRequest` subtypes, one record type per service (§7.1) | 5 min take leases, renewed per model round trip |
| `knowledge` | LEASE_RACE | `Finding`, `Entity`, `Relation`, `Claim`, `Digest` | long (30 d); the knowledge base is retention, and the graph's replay source |
| `signals` | LEASE_RACE | `SentimentScore`, `Contribution`s to the aggregate, `Estimate` | short (1 h); signals are perishable |
| `votes` | LEASE_RACE | proposals, ballots, decisions (the vote capability's own space) | ballots 1 h |
| `orders` | ORDERED | `TradeOrder`, `Fill` | coordinator on `planner`, `gpt`, `claude` |
| `reports` | LEASE_RACE | `Dossier`, `Deck`, content-addressed when large | 30 d |
| `mcp-calls` | LEASE_RACE | `McpToolCall` and `McpToolResult` from the Micronaut import (§7.2) | 5 min |

Tags carry the inquiry id (`inquiry=INQ-42`), the ticker (`ticker=ACME`) and the service
(`service=x-search`) on every record, so a `where`/`tags` filter routes without decoding and
the console's data map reads like a case file.

### 5.3 The wire module

`superfriends-wire` holds the records. The shape every record shares: an `inquiryId`, the
`issuedBy` service name, an `asOf` instant, and a `sources` list of URLs or entry ids so
every claim is traceable. Sketch:

```java
public record Inquiry(String inquiryId, String question, List<String> tickers, Budget budget) {}
public record Finding(String inquiryId, String service, String ticker, String kind,   // news, filing, post, price, entity
                      String text, List<Source> sources, double confidence, Instant asOf) {}
public record Entity(String inquiryId, String kind, String name, Map<String,String> facts, List<Source> sources) {}
public record Relation(String inquiryId, String service, Ref subject, String predicate, Ref object,  // ACME --ceo--> J. Doe
                       List<Source> sources, double confidence, Instant asOf) {}                      // Ref = (kind, name)
public record SentimentScore(String inquiryId, String ticker, String service, double score, int sample, Instant asOf) {}
public record Thesis(String inquiryId, String ticker, String author, String position, String rationale, double conviction) {}
public record TradeOrder(String inquiryId, String ticker, String side, String instrument, int quantity, String decisionId) {}
public record Dossier(String inquiryId, String markdown, List<String> findingIds) {}
```

`Finding` carries an `about` list of `Ref`s (the entities it is evidence for) and
`Relation` is the edge type: `entity-lookup`, `document-digest` and `filings` write relations
as well as findings, so the graph gets typed edges from the services that know them rather
than re-extracting them. Service request records, one class per service (§7.1), live here
too, because the planner needs the input and output types of a card to compose it.

---

## 6. The knowledge base: one space, two assets

### 6.1 What goes in

Every service writes `Finding`s, `Entity`s and `Relation`s to `knowledge`, never to the
caller. A finding is small text with sources. Large payloads (a filing section, a
transcript, a rendered chart) ride the block exchange as content-addressed entries, so
replication stays cheap and an identical document fetched twice is stored once.

The space is the system of record. Both assets below are projections of it: each can be
thrown away and rebuilt by replaying `knowledge` with `readAll`, which is what each does on
a cold start. Neither is written to directly by any agent.

### 6.2 Asset one: the vector store (`gpt`)

The `gpt` peer runs a Spring AI `VectorStore` (the in-memory `SimpleVectorStore` for the
demo, pgvector under a profile) and serves it as a fleet data asset named `vectors` with
`VectorStoreAssetProvider` through the connector SDK's `ConnectorRuntime`. A `@SpaceNotify`
on `knowledge` embeds each new `Finding` and `Entity` into the store, so the asset is the
knowledge base's semantic index. It answers "what do we have that reads like this".

### 6.3 Asset two: the knowledge graph (`graph`)

`superfriends-graph` is a Clojure peer. Its whole job is three verbs: **join**, **watch**,
**answer**.

- **Join.** `fleet/start` with the `superfriends` group by seed, roles `[:member]`, no
  agents bound. It publishes no AgentCard. The only advertisement it issues is the
  `AssetCard` for `graph`.
- **Watch.** `space/notify!` on `knowledge`, `signals`, `votes`, `orders` and `reports`,
  with `read-all` replay on start. Every entry becomes a transaction against a DataScript
  database: an `Entity` is an entity, a `Relation` is a ref-typed attribute between two
  entities, a `Finding` is an evidence node linked to each `about` ref, a `SentimentScore`
  and a ballot and a fill are dated facts about a ticker. Every datom carries provenance:
  the entry id, the issuing peer and agent, the attestation, and `asOf`. Lease expiry
  (`EXPIRED` events) retracts the entry's facts, so the graph forgets what the space forgot.
- **Answer.** The peer `reify`s `AssetProvider` (interop into `agentspaces-connect-core`;
  the Clojure library has no connector namespace yet, so the example carries a forty-line
  `superfriends.connect` wrapper that a later `agentspaces.connect` namespace can replace)
  and starts a `ConnectorRuntime` on the `data` space. `describeAssets` returns one card,
  `graph`, with its query names and freshness. `query` dispatches on a `q` parameter:

  | `q` | Parameters | Returns |
  |---|---|---|
  | `facts` | `kind`, `name` | every attribute of one entity with sources and `asOf` |
  | `neighbors` | `kind`, `name`, `depth` (default 1), `predicate` (optional) | the subgraph around an entity: rows of `(subject, predicate, object, confidence, source)` |
  | `path` | `from`, `to`, `maxDepth` | the shortest chain of relations between two entities, if any |
  | `timeline` | `ticker`, `since` | findings, sentiment, ballots, fills for a ticker in time order |
  | `coverage` | `inquiryId` or `ticker` | per service: count of findings, newest `asOf`, oldest source; the planner's "do we already know enough" answer (§6.5) |
  | `contradictions` | `ticker` | pairs of claims about one subject with opposite polarity or conflicting values, with both sources |
  | `datalog` | `query` (EDN), `args` | a raw Datalog query; off by default (`graph.raw-queries=false`), because a query is model input and model output |

  Rows are `Map<String,String>`, as the SDK requires, with EDN in a `value` column for
  anything structured. Results are leased and pull-once, like any asset: two peers asking
  the same `neighbors` question inside the freshness window read one answer from the space.

The store is DataScript on the JVM: in-process, no server, no disk, a schema in EDN, and
Datalog for queries. It holds nothing the space does not hold, so a restart is a replay of
`knowledge` and the other watched spaces, which is the recovery story and the only one
needed; the space is the durable record, the graph is an index over it. History questions
("what did the fleet know when it voted") are answered from the space's `asOf` stamps and
the entry ids a decision cites, not from the store. The schema lives in
`superfriends-graph/resources/schema.edn` and mirrors the wire records one to one, so a
new record type is a new schema block and a new transact function, nothing else.

The graph peer is also the one place where cross-inquiry knowledge accumulates: an entity
seen in inquiry 41 is the same entity in inquiry 42, so the second inquiry about ACME's CEO
starts with last week's relations already in place. That is the difference between a
research tool and a chat.

### 6.4 RAG on every vendor, over both assets

Each peer grounds its model calls in the shared knowledge base, in its framework's idiom,
and each retrieval step asks both assets: the graph for the entity's facts, neighbours and
timeline, the vector store for passages that read like the question.

| Peer | How the context gets in |
|---|---|
| `gpt` | a `QuestionAnswerAdvisor` over the local `VectorStore`, plus `fetch_fleet_data` as a tool for the model's own follow-ups against `graph` and `vectors` |
| `claude` | a LangChain4j `RetrievalAugmentor` with two `ContentRetriever`s, one over `DataQueryClient` against `vectors`, one against `graph` (`neighbors` and `timeline` for the inquiry's tickers), merged by a `ContentAggregator` |
| `grok` | the same two retriever classes, shared by source with `claude` (a small `superfriends-rag` package; promote it to a module if it grows) |

The effect: a finding Grok's `x-search` wrote at 10:02 is in Claude's context for the
`report` call at 10:04 as a passage, and the relation `document-digest` extracted at 10:03
is in the same context as a fact with its source, with no vendor seeing another's key and no
peer holding a copy of either store.

### 6.5 Ask the graph first

The rule the hall runs by: **no model call without a recall step before it.** A model is
the most expensive and least reliable source in the fleet, so every service and the chair
query the graph before calling one.

- **In the planner.** The first action in every plan is `recall`: `coverage` on the graph
  for the inquiry's tickers and entities, plus a `vectors` search for the question. If
  coverage is fresh (newer than the inquiry's `maxAge`, default six hours) and complete for
  a service, the planner's world state already has that service's postcondition and GOAP
  does not schedule the service. A second inquiry about the same ticker inside the window
  skips `filings`, `entity-lookup` and `fundamentals` entirely and spends its budget on
  what changed: `x-search`, `buzz`, `options-chain`.
- **In the services.** Each service's take method begins with `facts` or `neighbors` for
  its subject and passes the result to the model as context, so `document-digest` does not
  re-extract the CEO's name from the proxy statement when the graph already has it with a
  source; it extracts what is new and writes relations for that.
- **In the ballots.** Each vendor's `@Ballot` agent gets `timeline`, `contradictions` and
  the current `Position` for the ticker. The thesis must cite graph facts by source; a
  thesis that cites nothing is still a valid ballot, but the dossier marks it as such.
- **For a person.** The console's "Ask the hall" command runs a graph query and shows rows
  with sources, with no model in the loop. Most questions an analyst asks about a dossier
  ("who said that, when, based on what") are graph queries.

The fleet test proves the rule: a second inquiry for the same ticker makes fewer
`ServiceRequest` writes and fewer `ModelRequest` writes than the first, and the counts are
read from the spaces.

### 6.6 Semantic discovery of services

`agentspaces.capabilities.semantic` is on, with a real embedder (`SpringAiEmbedder` on
`gpt`, `LangChain4jFleet.embedder` on the others, all declaring the same model name so
peers rank alike). The planner's "find me a service that can do X" is a semantic query over
cards, which is how §7's newcomer is found by description rather than by name. The `graph`
peer takes no part in this: it has no card to rank and no embedder to declare.

## 7. Services as microservices on the fabric

### 7.1 The contract

A service is an agent with one `@SpaceTake` on `tasks` for its own request type and a
`Finding` (or `Entries` of findings) as its return. The request type is the service's
address: the planner writes an `XSearchRequest` and whichever peer takes `XSearchRequest`
does the work. That is the whole registry.

```java
// on grok (plain Java, bound by FleetRuntime.bind)
@AgentSpec(name = "x-search", description = "Finds recent posts on X about a ticker, cashtag or account")
public class XSearch {
    @SpaceTake(space = "tasks", lease = "5m", resultSpace = "knowledge", resultLease = "30d",
               description = "Recent X posts about the subject, as findings with post URLs")
    public Entries search(XSearchRequest request) { ... }     // Entries.of(finding1, finding2, ...)
}
```

The card the binder publishes (`x-search`, consumes `XSearchRequest`, produces `Finding`)
is what every other feature reads: the LangChain4j and Spring AI tool providers turn it
into `fleet_x-search_XSearchRequest` for a model's tool loop, `RemoteActions` turns it into
a typed action for Embabel, and the Micronaut MCP export can publish it to an outside MCP
client.

`tasks` is an AUCTION space. Each service peer's `@BidFunction` bids its estimated cost
(tokens times the vendor's price per token, from the card's declared price), so when two
peers offer the same service the cheaper one takes it. The demo shows this with
`social-sentiment`, offered by `grok` on Grok 4 and, under `-Plive`, by `gpt` on
`gpt-5-mini`; the bid decides.

### 7.2 Outside tools: MCP in, MCP out

Each framework brings outside tools in its own way, and the fleet makes them one catalogue:

- **Micronaut import.** `claude` configures MCP clients for the servers it fronts
  (`edgar`, `wikidata`, `fetch`, `markitdown`) and sets
  `agentspaces.micronaut.mcp.import.enabled=true`. Each server becomes an AgentCard
  (`mcp-edgar`, `mcp-wikidata`, ...) with one `take` action per tool. Any peer, including a
  Python one, calls those tools by writing an `McpToolCall` to `mcp-calls`; only `claude`
  holds the connection.
- **Spring tool loop.** `gpt` attaches MCP clients (market data, chart rendering) as Spring
  AI tool callbacks, so its services use them inside the model loop; the results that
  matter are written to `knowledge` as findings.
- **LangChain4j `McpToolProvider`.** `grok` and `search` use LangChain4j's own MCP client
  for the tools they own (xAI's search lives in the model call itself; `search` wraps Brave
  or Tavily).
- **Export.** `claude` also exports the fleet's catalogue on its MCP server
  (`agentspaces.micronaut.mcp.export.enabled=true`, `include-agents` listing the hall's
  services), so Claude Code, Claude Desktop or any MCP client can call `x-search` or
  `report` as a tool and the call runs on whichever peer offers it. This is the hall's
  outside door.

### 7.3 Candidate MCP servers

Verify each before adoption; servers move. "Canned" means the no-key run replaces it with
fixtures in `mcp/fixtures`.

| Purpose | Candidate | Peer | Canned |
|---|---|---|---|
| SEC filings | an EDGAR MCP server (full-text search, section extraction) | `claude` (import) | three 10-K sections, one 8-K |
| Market data and fundamentals | Alpha Vantage's official MCP, or Polygon's | `gpt` (tool loop) | 30 days of OHLCV for two tickers |
| Options chain | the same market-data server if it serves chains; otherwise a tiny local server over a fixture | `gpt` | one chain snapshot |
| Macro data | FRED (Federal Reserve) MCP | `gpt` | CPI, rates, two series |
| Entities | Wikidata or Wikipedia MCP; OpenCorporates; OpenSanctions | `claude` (import) | six entities |
| Web search | Brave Search MCP or Tavily MCP | `search` (late joiner) | ten results |
| Fetch and convert | `fetch` (reference server), Microsoft `markitdown` (PDF, HTML, pptx to Markdown) | `claude` (import) | one transcript PDF |
| Charts | QuickChart MCP, or a local matplotlib server | `gpt` | rendered PNG |
| Slides | an Office PowerPoint MCP server, or Marp from Markdown | `claude` | a 6-slide deck |
| Reports | Pandoc MCP (Markdown to PDF/DOCX) | `claude` | the dossier as PDF |
| Reasoning aid | `sequential-thinking` (reference server) | `planner` | not needed |
| Calendar | an earnings-calendar endpoint on the market-data server | `gpt` | next earnings date |

The X search itself is not an MCP server: Grok's Live Search runs inside the xAI API call
with the `x` source enabled, which is the reason `grok` owns that service. If the
OpenAI-compatible client cannot pass xAI's search parameters, `x-search` calls xAI's REST
endpoint directly from the peer; the service contract to the fleet is unchanged either way.

### 7.4 The newcomer: a service added to a running fabric

The demo's set piece. With an inquiry running, `run-demo.sh --join-search` starts the
`search` peer:

1. It joins by seed and publishes the `web-search` card (consumes `WebSearchRequest`,
   produces `Finding`).
2. The console's cards panel shows it within a card cadence (two seconds).
3. `FleetToolsChangedEvent` fires on `gpt`; the next model call there has
   `fleet_web-search_WebSearchRequest` in its tool list. On `grok` and `claude` the
   `ToolProvider` is live by construction.
4. `EmbabelRemoteActionsDeployer` on `planner` redeploys the generated fleet agent with one
   more action; the next inquiry's plan includes `web-search` because the goal
   (`Dossier`) now has a cheaper path through it.
5. The running inquiry's chair, which re-plans at each stage boundary, picks it up before
   the dossier step.

Stop the `search` peer and its card lapses within its lease; the tool disappears; the
planner's next generation is without it (Embabel keeps the stale action until restart, as
the bridge README notes; the plan records this limit).

---

## 8. The planner: Embabel kicks off inquiries

`superfriends-planner` is Spring Boot with `embabel-agent-starter` and
`embabel-agentspaces`, in the shape of opscenter's Embabel application. Its local `@Agent`
knows how to turn a question into an `Inquiry` and a `Dossier` into a `Verdict`
(`@AchievesGoal`). It cannot get from one to the other. The bridge generates an `@Agent`
from the fleet's cards, one typed `@Action` per card, and `AgentPlatform.createAgent`
composes everything into one planning space. GOAP finds the path:

```
ask -> recall -> x-search -> social-sentiment -> filings -> entity-lookup -> report -> verdict
```

`recall` is a local action on the planner (§6.5): it queries the `graph` and `vectors`
assets and asserts into the world state whatever the fleet already knows, so a repeat
inquiry plans a shorter path. Four things the planner does beyond opscenter:

1. **Fan-out at a stage.** Several services consume the same `Inquiry`-derived request
   types, so the plan has parallel branches; the bridge's actions are leased round trips,
   so the branches run on their peers concurrently, and a `@SpaceJoin` on `planner`
   (`LEASED`, keyed by `inquiryId`, parts `Finding` from each required service, `settle`
   for the optional ones) fires once when the evidence is in and hands the planner its
   next state.
2. **Re-planning on discovery.** The deployer redeploys when the action set changes; the
   chair runs a plan per stage rather than one plan per inquiry, so a service that appears
   mid-inquiry is used (§7.4).
3. **Budget.** The `Inquiry` carries a token and dollar budget. The chair reads the usage
   estimate (`read_estimate` over the usage epoch) at each stage and stops planning when the
   budget is spent, writing a `Finding` of kind `budget-exhausted` so the dossier says so.
4. **Recall before spend.** The planner's world state is seeded from the graph's `coverage`
   answer, so a service whose postcondition is already satisfied by fresh knowledge is not
   scheduled, and the plan's cost function counts a model call as dearer than a graph query.

The planner's own model is Embabel's `default-llm`, served by the fleet: `SpringAiLlmService`
over the `FleetChatModel`, so the chair itself holds no key and its calls route to whichever
vendor the inquiry's `preferredModel` names. That is the common room paying off in the hall.

A second entry point is a person: the console's "Open inquiry" command writes an `Inquiry`
with the operator's name, and the chair picks it up like any other.

---

## 9. Deciding: votes, estimates and the ordered log

### 9.1 Buy, sell or hold by quorum

When the join fires, the chair opens a motion. In 0.3.0 that is one annotation:

```java
@SpaceJoin(space = "knowledge", key = "inquiryId", mode = LEASED, settle = "20s")
@Propose(vote = "votes", prefix = "position:", key = "inquiryId",
         options = {"buy", "sell", "hold"}, quorum = 3, lease = "30m")
public String callTheQuestion(@Part List<Finding> findings, @Part(optional = true) Estimate sentiment) {
    return "Position on " + ticker(findings) + " given " + findings.size() + " findings and sentiment " + sentiment;
}
```

(In 0.2.0: `@SpaceNotify` on the joined marker and a `Motion.of(...)` return.)

Each vendor peer has one `@Ballot` agent. It reads the knowledge base for the inquiry
through both assets (the graph's `timeline` and `contradictions` for the ticker, the vector
store's passages for the question), asks its own model for a `Thesis` (position, rationale,
conviction) as structured output, writes the thesis to `knowledge` so the dossier can quote it, and casts
the ballot. Three peers, three ballots, QUORUM counts one per peer, so a vendor cannot vote
twice by running two agents. The decision carries the tally and every ballot's rationale.

The electorate is narrowed to holders of fresh cards tagged `role=analyst`, so the `search`
newcomer, which has a card but no analyst, is not a voter. A ballot from a peer whose
`MODEL_SERVE` grant lapsed is still a valid ballot; the vote is about the peer's identity,
not its model.

What the demo makes visible: the three models disagree more often than not. Grok sees
momentum on X, GPT sees the balance sheet, Claude sees the risk factors in the 10-K. A
`hold` with a 2-to-1 tally and three rationales is a better research artifact than any one
model's answer, and the console shows all three.

### 9.2 Sense, then decide

`social-sentiment` returns `Contribution.to("sentiment:" + inquiryId, score)` beside its
finding. The aggregate capability averages contributions fleet-wide with no collector
(AVG, so replica count does not multiply it). An `@OnEstimate` on `planner` fires once when
the epoch settles and writes the `Estimate` that the join above takes as its optional part.
Nothing polls, and a late sentiment service that joins the fabric simply adds mass to the
next epoch.

The usage epoch is the same mechanism pointed at spend: the chair's budget check in §8.

### 9.3 Exactly once: the paper trade

An `@OnDecision` agent on `planner` turns a `buy` or `sell` decision into a `TradeOrder` on
`orders`. `orders` is ORDERED with a Raft coordinator among `planner`, `gpt` and `claude`
(`group.ordered("orders", coordinator)` in code, as opscenter does, since the starter cannot
infer the member set). `Operations.Executor` agents on `gpt` and `claude` race with
`@OrderedTake`; the log commits exactly one, which writes a `Fill` against the paper book
and a `Finding` of kind `execution`. The irreversible call is last and keyed by the entry
id, so a crash between fill and completion repeats nothing.

A `@SpaceReduce` on `gpt` folds `Fill`s per ticker into a `Position` accumulator, the paper
portfolio, readable by the console and by the next inquiry's RAG context (the models know
what the book already holds).

### 9.4 The human step

As in opscenter, a person can be in the loop: `SUPERFRIENDS_OPERATOR=console` makes the
executor wait for a signed `Approval` from the console before taking the order. Without it
the simulated operator approves what the quorum approved.

---

## 10. Output: dossiers, decks, reports

The `report` service on `claude` takes `ReportRequest`, reads every finding, entity, thesis
and decision for the inquiry, and writes a `Dossier` in Markdown with a sources section
where each claim cites finding ids and URLs. `deck` turns the dossier into slides through
an MCP server (PowerPoint or Marp), `chart` on `gpt` renders the price-and-sentiment figure
the dossier embeds. All three land in `reports` as content-addressed entries; the console
serves them as downloads; `run-demo.sh` copies them to `./out/INQ-42/`.

The dossier's last section is generated from the space, not the model: the decision, the
tally, each ballot's rationale, the order and fill, and the usage per vendor for this
inquiry. It is the audit trail rendered. An appendix is generated from the graph: the
entity subgraph for the inquiry (`neighbors` at depth 2) rendered as a figure by `chart`,
and the `contradictions` table, so a reader sees what the fleet knew, how it connects, and
where the sources disagree.

---

## 11. Running without keys, and turning the lights on

| Level | What is live | How |
|---|---|---|
| 0 | nothing | scripted models on every peer (one `ScriptedChatModel` for Spring AI, one scripted LangChain4j `ChatModel` for the others), MCP fixtures from `mcp/fixtures`; the fleet test runs at this level in CI |
| 1 | one vendor | set one of `XAI_API_KEY`, `OPENAI_API_KEY`, `ANTHROPIC_API_KEY`; that peer serves its real model, the others stay scripted; the common room already proves cross-vendor routing |
| 2 | all vendors | all three keys |
| 3 | all vendors and data | plus the MCP servers' keys (Alpha Vantage, Brave or Tavily) under `-Plive` |

The scripted models answer by request shape, not by prompt text: a request carrying a
`Thesis` format instruction gets a thesis whose position is read from the fixture for the
ticker, so the quorum at level 0 still produces a split vote and the join still fires.

---

## 12. Versions, risks and fallbacks

**Versions.** AgentSpaces 0.2.0 from Central; Spring Boot 4.1.1, Spring AI 2.0.1, Jackson
2.21.7 first in `dependencyManagement` (opscenter's lesson); Micronaut 5.2.1 (Java 25
bytecode: run on JDK 25); LangChain4j 1.20 (what Micronaut's platform resolves), with the
1.22 profile the LangChain4j project already carries; Embabel 1.5.2 under `-Pembabel`.

**The graph peer.** Clojure 1.11 on `agentspaces-clj` 0.2.0 (Clojars) with
`agentspaces-connect-core` 0.2.0 added for the connector SDK, and DataScript (JVM) for the
store; no other database, now or as a profile. It runs as its own JVM in
every configuration, including the fleet test, which spawns it the way example 19 spawns
its cross-JVM worker; the test's deterministic check is that the graph answers `coverage`
for an inquiry with the counts the test read from `knowledge` itself.

**Vendor clients.**

| Peer | Client | Note |
|---|---|---|
| `grok` | LangChain4j `OpenAiChatModel` with `baseUrl=https://api.x.ai/v1` | xAI's API is OpenAI-compatible; no `langchain4j-xai` module exists in the local repository. Live Search parameters may need a direct call (§7.3). Verify at build. |
| `gpt` | `spring-ai-starter-model-openai` | standard |
| `claude` | `micronaut-langchain4j-anthropic` (already a dependency of `agentspaces-micronaut-langchain4j`) | standard |

**0.3.0 verbs.** `@Propose`, `@SpaceJoin`, `@SpaceReduce`, `@OnEstimate`, `Entries` and
`where` are built and green but not on Central. The project resolves them from the local
repository (`mvn install` in `agentspaces/` first). Each has a 0.2.0 fallback the plan can
retreat to if the demo must run on Central artifacts only: `Motion` return for `@Propose`,
a hand-written gather with `readAll` under a `@SpaceNotify` for the join (with the join
trap in mind: never guard fire-once by reading your own output), the aggregate client for
`@OnEstimate`, and a single-writer accumulator for `@SpaceReduce`.

**Risks.**

1. *Three frameworks in one reactor.* Micronaut wants Jackson 3 and JDK 25; Spring wants
   Jackson 2 pinned. Separate modules keep the classpaths apart; the fleet test runs the
   Micronaut peer as a separate JVM (as example 19's `CrossJvmInteropTest` does) rather than
   in-process. Decide in phase 1 whether the in-JVM fleet test holds `grok`, `gpt` and
   `planner` only and spawns `claude`.
2. *Embabel's stale actions.* A vanished service stays in the planner's previous generation
   until restart. Acceptable for the demo; stated in the README.
3. *Vendor API drift.* Model names in this plan (`grok-4`, `gpt-5`, `claude-opus-4-6`) are
   configuration, never code, and the catalogue is read from YAML.
4. *MCP server churn.* Every server in §7.3 is a candidate until verified; fixtures make the
   demo independent of them.
5. *Cost.* Level 3 runs cost real money per inquiry; the budget in the `Inquiry` and the
   chair's usage check are the brake, and `run-demo.sh` defaults to one inquiry.
6. *Financial content.* The README and every dossier carry the line that nothing here is
   investment advice and that the paper book is not a brokerage.
7. *Graph schema drift.* The schema mirrors the wire records; a record change is a schema
   change and a replay. DataScript rebuilds from the space on every start, so drift costs a
   replay and nothing else.
8. *The graph as model input.* Raw Datalog from a model is off by default; the named
   queries are the surface. A row's `source` column is a URL or an entry id the model did
   not write, which is what makes the dossier's citations checkable.
9. *No connector namespace in the Clojure library.* The example's interop wrapper is a
   stopgap. Promote it to `agentspaces.connect` in `agentspaces-clj` once it has settled,
   and note it in L3L4-COVERAGE.md as a gap closed.

---

## 13. Phases

Each phase ends green under `mvn verify` at level 0 and with a README section written.

| Phase | Deliverable | Proof |
|---|---|---|
| 1. Skeleton | aggregator, wire module, three peers joining one group on loopback, console on `planner`, ports as §3 | fleet test: three cards visible on every peer |
| 2. Common room | model servers and clients, memory, usage on all three; the round robin | nine cross-vendor calls attested; a conversation resumed across frameworks after a kill |
| 3. Services | the §2 services with fixtures; `tasks` under AUCTION with bids; Micronaut MCP import for `claude`'s servers | each service's finding lands in `knowledge` with sources and tags |
| 4. Knowledge | vector store asset on `gpt`; embedding notify; the `graph` peer (join, watch, replay, the seven named queries, the asset card); RAG over both assets on all three vendors; entity reduce | `claude`'s report call quotes a finding `grok` wrote; identical query served once; `coverage` matches counts read from `knowledge`; a lapsed entry's facts are retracted |
| 5. Chair | Embabel planner over the bridge; the `recall` action; the stage join; budget check; console "Open inquiry" and "Ask the hall" | a plan that includes every service; the join fires once per inquiry; a repeat inquiry writes fewer service and model requests |
| 6. Decision | ballots on three peers, the motion, sentiment estimate, ordered paper trade, position reduce, operator gate | split tally recorded; one fill for two executors; a crashed executor repeats nothing |
| 7. Newcomer | `search` peer; `--join-search`; redeploy and re-plan | the running inquiry's dossier cites a web-search finding that did not exist when the inquiry began |
| 8. Output | report, deck, chart services; downloads; `out/` | a dossier with a sources section and the audit section generated from the space |
| 9. Live | keys per level (built: a key in the environment turns that peer live, `run-demo.sh` passes them through; Grok's Live Search behind `XAI_API_KEY`, 2026-10-14); MCP servers verified and configured; a recorded live run | one real inquiry end to end; usage panel shows three vendors |
| 10. Write-up | README, a chapter in the workflow guide, an entry in FEATURES.md §10 | reviewed |

Phases 2, 3 and 4 can proceed in parallel once 1 is in. Phase 7 is the demo's set piece and
should be rehearsed before 9.

---

## 14. What this shows, in one paragraph each

**To a framework audience.** Spring AI, LangChain4j and Micronaut each keep their own idiom
(advisors and `ChatClient`, `AiServices` and `ToolProvider`, `@AiService` and the MCP
bridges) and still form one fleet, because the library for each plugs into that framework's
extension points and the wire underneath is shared. No peer has to know what the others are
written in.

**To a model audience.** Three vendors, each used for what it does best, with a quorum
rather than a router deciding between them, and every model grounded in the same evidence
through one shared knowledge base. Keys stay where they were issued.

**To an OSINT or research audience.** A research desk is a fabric of small services, and
the fabric does the coordination: a new source is a new peer, discovered and planned around
within seconds; every fact has a source; every decision has a tally and rationales; every
report is generated from a signed, replayable record of how it was reached.

**To a data audience.** Two assets, one fabric: a vector store and a knowledge graph, each
on the peer that is good at it, each a projection of the same signed records, each queried
through the same data-query capability with the same pull-once leases. The knowledge graph
is the memory that outlives an inquiry and the thing the fleet consults before it spends a
token. An asset peer is a first-class member of the fabric with no agent in it.

**To the AgentSpaces project.** This is the example that touches everything: all three host
libraries plus the Clojure bindings, the model wire, the connector SDK with two kinds of
asset, the Embabel bridge, MCP in both directions,
all three conflict strategies, the vote, the aggregate, the ordered log, and five of the
0.3.0 verbs, in one scenario that a person can watch on the console.
