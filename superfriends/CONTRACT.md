# Superfriends: the build contract

What every peer must agree on so the fleet works as one. PLAN.md says why; this says exactly what.
Read it whole before building a peer. The wire records (`wire/`) and the shared helpers (`common/`)
are built and installed in the local repository; use them, do not redefine them.

## 1. Layout and build

```
agentspaces-example-apps/superfriends/
  pom.xml          aggregator only; every module manages its own dependencies (no parent)
  wire/            ai.badmonkey.agentspaces.examples:superfriends-wire:0.6.0   the records   (DONE)
  common/          ai.badmonkey.agentspaces.examples:superfriends-common:0.6.0 the helpers   (DONE)
  grok/            plain Java on agentspaces-runtime + agentspaces-langchain4j, xAI
  gpt/             Spring Boot 4.1 + agentspaces-spring-boot-starter + agentspaces-springai, OpenAI
  claude/          Micronaut 5.2 + agentspaces-micronaut-langchain4j (+ -mcp), Anthropic
  planner/         Spring Boot 4.1 + starter + agentspaces-springai + console (+ Embabel under -Pembabel)
  search/          plain Java on agentspaces-runtime, the late-joining web-search peer
  graph/           Clojure deps.edn on agentspaces-clj + agentspaces-connect-core + DataScript (not a Maven module)
  fleet-test/      spawns every peer as its own JVM and drives the scenario
```

Rules for every Maven module:

- Standalone pom in the shape of `../opscenter/pom.xml`: `groupId ai.badmonkey.agentspaces.examples`,
  version `0.6.0`, `maven.compiler.release` 21 (25 for `claude`, Micronaut 5.2 is Java 25 bytecode),
  `-parameters` on, surefire 3.5.4. Import `ai.badmonkey.agentspaces:agentspaces-dependencies:0.6.0`.
  Spring modules import `com.fasterxml.jackson:jackson-bom:2.21.7` and `tools.jackson:jackson-bom:3.1.7`
  **before** every other BOM (opscenter's lesson). Micronaut module: copy the dependency management of
  `agentspaces-micronaut/pom.xml` (micronaut-platform 5.2.1 and its gotchas) rather than guessing.
- Depend on `superfriends-wire` and `superfriends-common` (version 0.6.0, resolved from `~/.m2`
  after `mvn install` at the root; the graph peer and the fleet test read them from there too).
- Every AgentSpaces artifact is 0.6.0 from Maven Central (`agentspaces-clj` from Clojars). The
  hall uses the 0.3.0 verbs (`@Propose`, `@SpaceJoin`, `@SpaceReduce`, `@OnEstimate`, `Entries`,
  `where`) and the 0.5.0 content swarm (section 12).
- Bind the `maven-dependency-plugin` `build-classpath` goal at `package` writing
  `target/classpath.txt` (`outputFile`), so the fleet test can spawn the module's main class with
  `java -cp target/classes:$(cat target/classpath.txt)`.
- `mvn -q -ntp verify` in the module must pass at level 0 (no keys, no network) in under four minutes.
- No `timeout` binary on this machine. Use absolute paths in commands. If the IDE's stale classes
  confuse a run, `mvn clean`.

## 2. The fleet

| Setting | Value |
|---|---|
| Group name | `superfriends` |
| Founding literal | `superfriends-v1` |
| Security profile | `dev-local` |
| Tick | 250 ms |
| Settle window | 200 ms on every space except tasks (1000 ms, §5) |
| Seed | `127.0.0.1:7801` (the planner); every other peer seeds from it |

Every peer registers **all twelve spaces** from `Hall.SPACES`, in this order:
`model-requests, conversations, usage, inquiries, tasks, knowledge, signals, votes, orders, reports,
data, mcp-calls`. All are LEASE_RACE with a 200 ms settle window except `tasks`, which is **AUCTION**
with a **1000 ms settle window**: every taker on it bids (§5), and the window must outlast gossip so
every bidder's claim arrives before the incumbent's take returns, or two peers run the task (the
200 ms window with a 250 ms tick did exactly that).

Ports. Every peer honours two environment variables so the fleet test and a demo can coexist:
`SUPERFRIENDS_BIND` (host:port to listen on) and `SUPERFRIENDS_SEEDS` (comma-separated host:port list).
Defaults:

| Peer | Bind | Other |
|---|---|---|
| planner | 127.0.0.1:7801 | console HTTP `SUPERFRIENDS_CONSOLE_PORT`, default 7890 |
| gpt | 127.0.0.1:7802 | |
| claude | 127.0.0.1:7803 | Micronaut HTTP server port -1 (off) unless `SUPERFRIENDS_HTTP_PORT` set |
| grok | 127.0.0.1:7804 | |
| search | 127.0.0.1:7805 | |
| graph | 127.0.0.1:7806 | |

In Spring and Micronaut YAML: `bind: ${SUPERFRIENDS_BIND:127.0.0.1:7802}` and
`seeds: ${SUPERFRIENDS_SEEDS:127.0.0.1:7801}`. A comma-separated list binds on Spring; on the Micronaut path the
starter's loader keeps it as one string, so the claude main splits it into a list property itself. The fleet
test and the demo pass a single seed.
Plain Java and Clojure read the variables themselves.

Capabilities: leave the starter defaults (`aggregate`, `vote`, `semantic-discovery` on; `ordered-log`
**off**, the desk forms it in code, §9). The votes space is the declared `votes` space
(`agentspaces.capabilities.votes-space: votes` is the default name). All peers keep the default
hashing embedder for semantic discovery so they rank alike.

## 3. The common room (model wire)

Each vendor peer serves its own model and calls the others through the fleet:

| Peer | Serves (model names from `Hall`) | Client | Memory | Usage |
|---|---|---|---|---|
| grok | `grok-4` | on | on, `conversation-id: explicit` | on |
| gpt | `gpt-5` | on | on, explicit | on, `metrics-space: usage` |
| claude | `claude-opus-4-6` | on | on, explicit | on |
| planner | nothing | on | on, explicit | on, `metrics-space: usage` |

Level 0 (no key): the peer's provider model is a **scripted model** of its framework
(`dev.langchain4j...ChatModel` for grok and claude, `org.springframework.ai...ChatModel` for gpt and
planner) whose answer is `Scripted.answer("<vendor>", <last user message text>)` from `common`, with
model name set to the served name and a token usage of a few tokens. Live (key set): grok uses
LangChain4j `OpenAiChatModel` with `baseUrl("https://api.x.ai/v1")` and `XAI_API_KEY`; gpt builds
Spring AI `OpenAiChatModel` from `OPENAI_API_KEY` (no Spring AI model starter: build the bean, as
opscenter's `Models` does); claude uses `micronaut-langchain4j-anthropic` with `ANTHROPIC_API_KEY`
(set `langchain4j.anthropic.enabled` from the key's presence in `main`, as the Micronaut AI example's
test toggles `langchain4j.open-ai.enabled`). Model names are configuration, never literals in code.

Every model prompt a service sends starts with `Scripted.marker(task, ticker)` on its own line (see
`Scripted` for the task names). A real model ignores it; the scripted model answers from it.

## 4. The hall: records, tags, leases

Records are in `ai.badmonkey.agentspaces.superfriends.wire`. Rules:

- Every hall write carries tags `Tags.of(inquiryId, ticker, service)` (`inquiry=`, `ticker=`, `service=`).
- Leases: knowledge 30d, signals 1h, tasks requests 1h, reports 30d, orders 1h, inquiries 1h.
- `Finding.kind` is one of `post, news, filing, fundamental, option, price, entity, digest, web,
  execution, budget-exhausted`. Every finding has at least one `Source` and an `about` list of `Ref`s
  that always includes `Ref.ticker(ticker)`.
- Write large text through the normal `write`; the block exchange handles payloads over 64 KiB.

## 5. Services

A service is one `@SpaceTake` on the `tasks` space for its request type (`Services.ALL` names them).
Conventions:

```java
@AgentSpec(name = "x-search", description = "...")           // @SpaceAgent on Spring/Micronaut
public class XSearch {
    @SpaceRef(Hall.KNOWLEDGE) Space knowledge;                // or take the Space from the facade in the constructor
    @SpaceTake(space = Hall.TASKS, lease = "5m", pollTimeout = "300ms",
               resultSpace = Hall.KNOWLEDGE, resultLease = "30d", description = "...")
    public ServiceDone search(XSearchRequest request) {
        String context = Recall.context(assets, request.ticker(), null);   // ask the graph first (§6)
        String answer = model(Scripted.marker("summarize", request.ticker()) + context + "\n" + prompt);
        ... write Finding/Entity/Relation entries to knowledge with Tags.of(...) ...
        return new ServiceDone(request.inquiryId(), request.ticker(), "x-search", count, Instant.now());
    }
}
```

The `ServiceDone` return is the take's result and the join's counting part: **every gather service
returns exactly one `ServiceDone` into `knowledge`**, even when it wrote nothing (findings = 0).

**Bids.** `tasks` is an AUCTION space, so every peer that takes from it carries exactly one
`@BidFunction(space = tasks) double bid(Object request)` (one per space per peer, on one of its home
services) returning `Bids.bid("<vendor>", request)` from `common`: the vendor's list price per token
times the service's expected tokens times a fit factor (1 for the vendor's home services, 3 for one it
merely also offers). gpt also offers `social-sentiment` (agent `social-sentiment-gpt`), so the auction
has two bidders and grok's home bid wins while grok is up. A take result is issued by the peer's space
writer (`<peer>/app` on every starter-built peer), so a test identifies the taker by issuer peer id.
Report-phase services return their product (`Dossier`, `Deck`, `Chart`) into `reports` instead.

| Service | Peer | Writes (level 0 from `Fixtures.of(ticker)`) |
|---|---|---|
| x-search | grok | one `Finding(kind=post)` per fixture post, source = the post URL, about = ticker + company; with `XAI_API_KEY` set it asks X itself through Grok's Live Search (`grok/LiveSearch.java`) and writes one finding sourced by the posts it cited |
| social-sentiment | grok | a `SentimentScore` to `signals`; **contributes** `Hall.sentimentEpoch(inquiryId)` with the score through `@CapabilityRef AggregateClient` (`start(epochId, score)`); one `Finding(kind=post)` summarizing |
| buzz | grok | one `Finding(kind=post)` with mentions and velocity |
| filings | gpt | one `Finding(kind=filing)` per fixture filing (source = filing URL, titled with its form and item, such as `8-K Item 5.02`); a `Relation` for each fixture relation with predicate in {ceo, cfo, chair} whose officer a filing names, cited to that filing alone |
| fundamentals | gpt | one `Finding(kind=fundamental)` with the ratios |
| options-chain | gpt | one `Finding(kind=option)` with IV, put/call, unusual activity |
| chart (report phase) | gpt | a `Chart` (SVG line of fixture prices) into `reports` |
| entity-lookup | claude | one `Entity` per fixture person and the company (facts from the fixture), every fixture `Relation`, one `Finding(kind=entity)` |
| document-digest | claude | one `Finding(kind=digest)` per claim the model returns (`digest` task JSON: `claims[]{claim, source}`) |
| report (report phase) | claude | the `Dossier` (§8) into `reports` |
| deck (report phase) | claude | the `Deck` into `reports` |
| web-search | search | one `Finding(kind=web)` per fixture web result; live: an MCP server when configured |

Level 0 service bodies may build their findings from the fixture directly; they should still make one
model call with the right marker so the model service, lease renewal and usage are exercised.

## 6. The assets

- **vectors** (gpt): Spring AI `SimpleVectorStore` over a deterministic hashing `EmbeddingModel`
  (no key) or OpenAI embeddings (key), served with `agentspaces.springai.vector-store`
  (`enabled: true, space: data, asset: vectors, freshness: 5m`). A `@SpaceNotify` on `knowledge`
  adds each `Finding` and `Entity` as a `Document` (metadata: inquiryId, ticker, kind, service, entryId).
- **graph** (Clojure): `AssetCard` named `graph`, served through `ConnectorRuntime` on the `data`
  space. Query parameter `q` selects the named query; rows are string maps:

| `q` | Parameters | Row columns |
|---|---|---|
| facts | kind, name | attribute, value, source, asOf |
| neighbors | kind, name, depth (default 1) | subject, predicate, object, confidence, source (subject/object as `kind:name`) |
| path | from, to (`kind:name`), maxDepth (default 4) | step, subject, predicate, object |
| timeline | ticker, since (optional ISO instant) | asOf, kind, text, source, service |
| coverage | ticker (or inquiryId) | service, findings, newest (ISO instant), oldest |
| contradictions | ticker | subject, a, b, sourceA, sourceB |
| datalog | query (EDN), args | the query's columns; refused unless `SUPERFRIENDS_GRAPH_RAW=true` |

The graph card's freshness is 5 s: its queries are in-memory, and a longer result lease would hand a
repeat inquiry the empty coverage answer of its predecessor.

`common`'s `Assets` is the client both use (`DataQueryClient` under it), and `Recall.context` and
`Recall.freshServices` are the two uses. A missing asset answers empty at once.

## 7. The chair (planner)

1. `@SpaceNotify(space = inquiries)` on `Inquiry`: list the gather services with a live card
   (`Cards.anyConsumer(discovery, requestType)` from `common`; a card's `consumes` entries are schema
   names `<class>#v1`, so an exact class-name match never hits), drop the ones
   `Recall.freshServices` says are fresh within `maxAgeMinutes` **unless the service is perishable**
   (`Services.Spec.perishable()`: x-search, social-sentiment, buzz are re-run on every inquiry, so a
   repeat inquiry always has something to vote on), write one request per remaining service to
   `tasks` (tags, 1h), and write `EvidenceExpected(inquiryId, ticker, n, names)` to `knowledge`. If none is
   available, write `InquiryClosed(outcome = "abandoned")` to `reports`.
2. `@SpaceJoin(space = knowledge, key = "inquiryId", mode = LEASED, settle = "5s", resultSpace = inquiries,
   parts = {@Part(EvidenceExpected.class), @Part(value = ServiceDone.class, countedBy = "EvidenceExpected.services"),
   @Part(value = SentimentEstimate.class, optional = true)})` returns `EvidenceJoined`.
3. `@Propose(space = inquiries, vote = votes, prefix = Hall.POSITION_PREFIX, key = "inquiryId",
   options = {buy, sell, hold}, quorum = 3, lease = "30m")` on `EvidenceJoined`; the question string is
   `"ticker=<T>;inquiry=<id>;findings=<n>;sentiment=<v>"` so a ballot agent can parse it.
4. `@OnEstimate(prefix = Hall.SENTIMENT_PREFIX, settle = "PT8S", tolerance = 0.01, resultSpace = knowledge)`
   writes `SentimentEstimate` (ticker looked up from the `Inquiry`).
5. `@OnDecision(space = votes, prefix = Hall.POSITION_PREFIX, resultSpace = orders, resultLease = "1h")`: for
   hold, write the report-phase requests (chart, report; the deck follows the dossier, item 7) to `tasks`
   and return null; for buy or sell return `Approval(approvedBy = "simulated-operator")` as the result,
   unless `SUPERFRIENDS_OPERATOR=console`, in which case write a `DeskWindow(stage = "approval")` leased
   for the vote's lease and return null: the operator's `Approval` is the event the next step reacts to.
   A `@SpaceNotify(space = orders)` on `Approval` returns `TradeOrder(instrument = "shares", quantity = 100,
   decisionId = proposalId)` once per decision (a second approval finds the order and returns null) and
   writes a `DeskWindow(stage = "fill")` leased `superfriends.chair.fill-wait` (20 s). A `@SpaceNotify`
   on `Fill`, or `@SpaceNotify(on = EXPIRED)` on either `DeskWindow`, writes the chart and report requests
   once (the fill is the event the dossier waits for; the lapse is how it is written without a
   position rather than never). Nothing in the desk blocks or polls (§9).
6. `@SpaceReduce(space = orders, key = "ticker", name = "position", accumulatorLease = "30d")` folds
   `Fill` into `PositionBook`.
7. `@SpaceNotify(space = reports)` on `Dossier` writes `InquiryClosed(outcome = "decided" or "held", summary)`
   to `reports`.
8. Console on `planner` (`agentspaces.console.enabled: true`, port from env, `command.enabled: true`,
   token `superfriends-operator`): commands `open-inquiry` (ticker, question), `ask-hall` (query, kind,
   name/ticker) answering from `Assets`, `approve` (inquiryId). A `ConsoleViewCustomizer` is optional.

## 8. Ballots and the dossier

Each vendor peer binds one ballot agent named `Hall.ANALYST_<VENDOR>`:

```java
@Ballot(space = Hall.VOTES, prefix = Hall.POSITION_PREFIX, lease = "30m")
public String vote(VoteCapability.Proposal proposal)
```

It parses ticker and inquiry from the question, gathers the inquiry's findings
(`knowledge.readAll(Template.of(Finding.class).where("inquiryId", eq(id)), 500)`) and
`Recall.context(assets, ticker, question)`, calls its model with `Scripted.marker("thesis", ticker)`, parses
`{position, rationale, conviction}` with `Json`, writes a `Thesis(author = agent name)` to `knowledge`, and
returns the position. An unparseable answer returns `hold`.

The dossier (claude's `report`): Markdown with the inquiry's question, then sections Decision (from
`VoteClient.decision(positionId)`: winner and tally, the dissenting theses, the paper fill when this
inquiry made the last one, and the fixture the data comes from), Summary, Theses (every `Thesis` for
the inquiry), Evidence (one bullet per distinct text, with every finding, service and source that
reported it; the summary is cut from findings that repeat it), Position (the `PositionBook` if any),
Sentiment (the estimate), Sources. Every section but Summary is generated from the space, and the model
writes the Summary. `findingIds` are the knowledge entry ids read
with `readAllEntries`.

## 9. The desk (ordered log) and approval

The orders space is ORDERED across `planner`, `gpt` and `claude` with no configured member list:
each binds a volunteer agent named `Hall.DESK_<PEER>` first (an `@AgentSpec` with a harmless
`@SpaceNotify(space = orders)` on `Fill` that logs), then on a background thread calls
`Rendezvous.formDesk(group, identity, "executor-<peer>", Hall.DESKS, Duration.ofSeconds(90))`, and only
then binds its executor:

```java
@OrderedTake(space = Hall.ORDERS, lease = "30s", pollTimeout = "2s", resultLease = "1h")
public Fill execute(TradeOrder order)   // price = Fixtures.of(ticker).lastPrice(), filledBy = peer name, logIndex = the commit index once this peer's log applied the claim (DeskLog)
```

Bind the executor through the facade (`group.bind(agent)`), not as a framework bean, because the
coordinator must be registered before the binding. The bean-bound volunteer may be a framework bean.
`Rendezvous.formDesk` holds takes under the orders space's registered writer name (`<peer>/app` under
the starters), because the binder refuses a coordinator whose holder differs from the writer.

Approval: if `SUPERFRIENDS_OPERATOR=console`, the decision writes a leased `DeskWindow(stage = "approval")`
and returns nothing; the operator's `Approval` (the console's `approve` command, or the analyst UI's
button) is what the order reacts to, once per decision. Otherwise the decision returns a simulated
`Approval(approvedBy = "simulated-operator")` and the same reaction places the order. The order's reaction
also writes a `DeskWindow(stage = "fill")` leased `superfriends.chair.fill-wait` (20 s); the `Fill`, or the
window's lapse, commissions the chart and the dossier, so the dossier carries the position the decision
produced when there is one and is written without it rather than never (§7 item 5). `PositionBook`
records `lastInquiryId` and `lastFillBy`.

## 10. Tests each module ships

Each module's test runs the peer in-JVM at level 0 beside an **observer**: a plain-Java
`FleetRuntime` (`agentspaces-runtime`, a test dependency on every module) founded on a free port with
the twelve spaces, which the peer seeds from (`SUPERFRIENDS_BIND`/`SEEDS` as system properties or
environment; make the peer accept both). The observer writes requests and reads results; for ballots
it `propose`s through `VoteClient` and awaits the `Thesis` and the ballot. Assert by reading spaces,
never by inspecting the agent. The claude and graph peers run as their own JVM in the fleet test,
but their own module tests may run in-process.

Spring peers: `SpringApplicationBuilder.properties(...)` are defaults below `application.yaml`, so
in-JVM overrides go through the `SUPERFRIENDS_*` placeholder names (as system properties or environment)
or `--key=value` command-line arguments.

## 11. Gotchas (from the other builds)

- **The CPU audit of 2026-10-11.** An hour-old fleet burned most of a core per peer on Ed25519 at
  the wire layer, because of two core behaviours since fixed: the peer advertisement was re-flooded
  on every 250 ms tick (now every 30 s, plus direct introductions and change-triggered floods), and
  push-sum epochs were gossiped forever (now silent once settled, forgotten after an hour). The
  usage sinks open an epoch per model per 30-second window, which is what made the cost grow by the
  minute. If a peer's CPU climbs over time again, take a flight recording (`jcmd <pid> JFR.start`)
  and count loopback packets (`netstat -ib`, interface `lo0`): CPU here is frame rate times 0.4 ms.

- A non-web Spring Boot main returns once the context is up and the fleet's threads are daemons, so the
  JVM exits at once and its cards linger for 15 minutes, fooling every other peer. Block main until the
  context closes (the gpt and planner mains do).
- A peer that cannot reach its seed keeps retrying: it retries a lost member's endpoints and re-dials
  its seeds, backing off 5, 10, 20, then 30 s (CHANGELOG 2026-10-12 and 2026-10-13), so the launch
  order no longer decides whether the fleet forms. The launcher and run-demo.sh still start the seed
  first so the demo's first inquiry does not wait on a retry.

- A taken (claimed) entry is invisible to reads; never guard fire-once by reading your own output.
- Register spaces before the node ticks (the frameworks do; the plain runtime does).
- One ordered log per peer per group; bind volunteer, form desk, then bind executor.
- A settle window must exceed the gap between the first and last contribution.
- Services run one task at a time per take loop; keep model calls short at level 0 (no sleeps).
- `where` and `tags` annotation values are constants; one class per routing value.
- A template names a concrete record type; never subscribe to `ServiceRequest`.
- Spring: pin Jackson 2 first; the Spring AI OpenAI model is built by hand, not by its starter.
- Micronaut: AOP can hide annotations (no `@Transactional`-style proxies on agents); one connector
  runtime per peer; `jackson-annotations` 2.22 pin; no QUIC; JDK 25.
- LangChain4j 1.20 is the line the Micronaut platform resolves; the plain-Java peers use it too.
  Its MCP module there is `langchain4j-mcp:1.20.0-beta30` (transport class `StreamableHttpMcpTransport`).
- Cards carry a 15-minute TTL and no revocation on close, so a stopped peer's card stays visible for
  up to 15 minutes; a request written for it then waits for a taker that is gone.
- `agentspaces-runtime` is not in the `agentspaces-dependencies` BOM; pin its version (0.6.0).

## 12. Files (the content swarm)

The hall's files travel over the content swarm (`aspace:cap/content-swarm`, AgentSpaces 0.5.0),
never inline in an entry. A file is named by its content root (a CIDv1); a `Source` cites it as
`swarm:<root>` (`Source.swarm`, `Hall.SWARM_SCHEME`). The helpers are `common/Swarm` (find the
group's swarm, publish and announce, list filings, fetch and read) and `common/FilingDocuments`.

- **Who runs it.** gpt, claude and the planner set `agentspaces.content.enabled: true`,
  `piece-size: 65536` and a file store at `${SUPERFRIENDS_CONTENT_DIR:target/content}` (run-demo.sh
  sets `out/content/<peer>` and empties `out/content` before each run). The fleet test's observer
  and `Inquire` use a memory store; the traffic audits leave the swarm off. grok, search and the graph do not run it. A peer without it
  gets an empty `Swarm.of(group)` and falls back to the inline records.
- **Pieces.** Every hall file is published with 64 KiB pieces (`Hall.SWARM_PIECE_SIZE`), the
  smallest the swarm allows, so a filing travels as several pieces.
- **Filings.** gpt's `FilingRoom` publishes every fixture filing when the peer is ready: name
  `<TICKER> <form> <section>.txt`, media type `text/plain`, attrs `kind=filing`, `ticker`, `form`,
  `section`, `url` (the EDGAR URL), `publisher`. The bytes are `FilingDocuments.document(fixture,
  filing)`, deterministic, so a restart republishes the same root. The `filings` service cites the
  EDGAR URL and the file. `document-digest` lists the ticker's filings (`Swarm.filings`, waiting up
  to 5 s for the manifests), fetches each (60 s), digests `FilingDocuments.narrative(bytes)`, and
  cites the file beside the claim's URL, titled with the filing's form and item; with no files it
  digests the fixture excerpts.
- **The file pack.** `chart` (gpt) publishes `chart.svg` (`image/svg+xml`); `report` and `deck`
  (claude) publish `dossier.md` and `deck.md` (`text/markdown`). Each is announced with an
  `Artifact(inquiryId, ticker, kind, name, root, size, pieces, mediaType, publisher, asOf)` in
  `reports`, lease 30 days, tagged like the record it accompanies; `kind` is one of
  `Hall.PACK` (`dossier`, `chart`, `deck`). The manifest carries `kind`, `ticker`, `inquiry` and
  `publisher` attrs and the same 30-day lease.
- **The archive.** The planner's `Archive` (`@SpaceNotify` on `Artifact`) fetches every announced
  file, so the pack is held by its author and the chair. `Inquire` waits up to 60 s for the three
  announcements, fetches each into `out/<inquiryId>/`, and prints which peers served it.
- **Tests.** `GptAppTest`: six filings in the swarm, each filing finding cites its file, a filing
  is several pieces and reads back whole, `chart.svg` equals the `Chart` record. `ClaudePeerTest`:
  with the observer publishing the ACME filings, each digest finding cites the URL and the file;
  `dossier.md` and `deck.md` equal the records. `FleetScenarioTest`: INQ-1's digests cite files,
  the pack is announced, `dossier.md` equals the dossier; then gpt is killed and an ACME filing is
  fetched whole with every byte from claude and none from gpt.
