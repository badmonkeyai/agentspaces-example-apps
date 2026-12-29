# Superfriends: the contract between the peers

This note describes what each Superfriends peer does, the spaces and entry types they share, and the
rules they agree on so six separate programs work as one fleet. [PLAN.md](PLAN.md) explains why we built
it; this note fixes the details. The wire records live in `wire/` and the shared helpers in `common/`,
and every peer uses those two modules for its records and helpers.

## 1. Layout and build

```
agentspaces-example-apps/superfriends/
  pom.xml          aggregator only; every module manages its own dependencies (no parent)
  wire/            superfriends-wire: the records
  common/          superfriends-common: the helpers
  grok/            plain Java on agentspaces-runtime + agentspaces-langchain4j, xAI
  gpt/             Spring Boot + agentspaces-spring-boot-starter + agentspaces-springai, OpenAI
  claude/          Micronaut 5.2 + agentspaces-micronaut-langchain4j (+ -mcp), Anthropic
  planner/         Spring Boot + starter + agentspaces-springai + console (+ Embabel under -Pembabel)
  search/          plain Java on agentspaces-runtime, the late-joining web-search peer
  graph/           Clojure deps.edn on agentspaces-clj + agentspaces-connect-core + DataScript (not a Maven module)
  fleet-test/      spawns every peer as its own JVM and drives the scenario
```

Each Maven module is a standalone pom in the shape of `../opscenter/pom.xml`:

- The group id is `ai.badmonkey.agentspaces.examples`, and every module shares the repository's version.
- The modules compile for Java 21, except `claude`, which compiles for Java 25 because Micronaut 5.2
  ships Java 25 bytecode. Every module compiles with `-parameters`.
- Each module imports the `ai.badmonkey.agentspaces:agentspaces-dependencies` BOM. `agentspaces-runtime`
  is outside that BOM, so the modules that use it pin its version.
- The Spring modules import the Jackson 2 BOM (`com.fasterxml.jackson:jackson-bom`) and the Jackson 3
  BOM (`tools.jackson:jackson-bom`) before every other BOM, a lesson from opscenter.
- The Micronaut module copies the dependency management of `agentspaces-micronaut/pom.xml`, so it
  inherits the Micronaut platform and its known fixes.
- Every module depends on `superfriends-wire` and `superfriends-common`. A `mvn install` at the root
  puts them in `~/.m2`, and the graph peer and the fleet test read them from there too.
- The AgentSpaces artifacts come from Maven Central, and `agentspaces-clj` comes from Clojars.
- The hall uses the coordination verbs `@Propose`, `@SpaceJoin`, `@SpaceReduce`, `@OnEstimate`,
  `Entries` and `where`, and the content swarm (section 12).
- Each module binds the `maven-dependency-plugin` `build-classpath` goal at `package` and writes
  `target/classpath.txt`. The fleet test uses that file to spawn the module's main class with
  `java -cp target/classes:$(cat target/classpath.txt)`.
- `mvn verify` in each module passes at level 0, with no keys and no network, in under four minutes.

## 2. The fleet

| Setting | Value |
|---|---|
| Group name | `superfriends` |
| Founding literal | `superfriends-v1` |
| Security profile | `dev-local` |
| Tick | 250 ms |
| Settle window | 200 ms on every space except tasks (1000 ms, section 5) |
| Seed | `127.0.0.1:7801` (the planner); every other peer seeds from it |

Every peer registers all twelve spaces from `Hall.SPACES`, in this order: `model-requests,
conversations, usage, inquiries, tasks, knowledge, signals, votes, orders, reports, data, mcp-calls`.
All of them are LEASE_RACE spaces with a 200 ms settle window, except `tasks`. The `tasks` space is an
AUCTION space with a 1000 ms settle window, because every taker on it bids (section 5). The window must
outlast gossip, so that every bidder's claim arrives before the incumbent's take returns. With a 200 ms
window and a 250 ms tick, two peers ran the same task.

Every peer reads two environment variables, so the fleet test and a demo can run side by side.
`SUPERFRIENDS_BIND` gives the host and port to listen on, and `SUPERFRIENDS_SEEDS` gives a
comma-separated list of seed addresses. The defaults are:

| Peer | Bind | Other |
|---|---|---|
| planner | 127.0.0.1:7801 | console HTTP on `SUPERFRIENDS_CONSOLE_PORT`, default 7890 |
| gpt | 127.0.0.1:7802 | |
| claude | 127.0.0.1:7803 | the Micronaut HTTP server port is -1 (off) unless `SUPERFRIENDS_HTTP_PORT` is set |
| grok | 127.0.0.1:7804 | |
| search | 127.0.0.1:7805 | |
| graph | 127.0.0.1:7806 | |

The Spring and Micronaut peers set these in YAML as `bind: ${SUPERFRIENDS_BIND:127.0.0.1:7802}` and
`seeds: ${SUPERFRIENDS_SEEDS:127.0.0.1:7801}`. Spring binds a comma-separated list directly. The
Micronaut starter's loader keeps the list as one string, so the claude main splits it into a list
property itself. The fleet test and the demo pass a single seed. The plain Java and Clojure peers read
the variables themselves.

The peers keep the starter's default capabilities: `aggregate`, `vote` and `semantic-discovery` are on,
and `ordered-log` is off, because the desk forms its log in code (section 9). The votes space is the
declared `votes` space, which is the default name for `agentspaces.capabilities.votes-space`. All peers
keep the default hashing embedder for semantic discovery, so they rank cards alike.

## 3. The common room (model wire)

Each vendor peer serves its own model and calls the other vendors' models through the fleet:

| Peer | Serves (model names from `Hall`) | Client | Memory | Usage |
|---|---|---|---|---|
| grok | `grok-4` | on | on, `conversation-id: explicit` | on |
| gpt | `gpt-5` | on | on, explicit | on, `metrics-space: usage` |
| claude | `claude-opus-4-6` | on | on, explicit | on |
| planner | nothing | on | on, explicit | on, `metrics-space: usage` |

At level 0, with no key, each peer's provider model is a scripted model in its own framework: a
`dev.langchain4j...ChatModel` for grok and claude, and an `org.springframework.ai...ChatModel` for gpt and
the planner. It answers `Scripted.answer("<vendor>", <last user message text>)` from `common`, reports the
served model name, and records a usage of a few tokens.

With a key set, each peer calls its vendor:

- grok uses the LangChain4j `OpenAiChatModel` with `baseUrl("https://api.x.ai/v1")` and `XAI_API_KEY`.
- gpt builds the Spring AI `OpenAiChatModel` bean itself from `OPENAI_API_KEY`, as opscenter's `Models`
  does, without a Spring AI model starter.
- claude uses `micronaut-langchain4j-anthropic` with `ANTHROPIC_API_KEY`. Its `main` sets
  `langchain4j.anthropic.enabled` from the key's presence, as the Micronaut AI example's test toggles
  `langchain4j.open-ai.enabled`.

Model names come from configuration and never appear as literals in code.

Every model prompt a service sends starts with `Scripted.marker(task, ticker)` on its own line; `Scripted`
lists the task names. A real model ignores the marker, and the scripted model answers from it.

## 4. The hall: records, tags, leases

The records live in `ai.badmonkey.agentspaces.superfriends.wire`, and every peer follows these rules:

- Every hall write carries the tags `Tags.of(inquiryId, ticker, service)`, which produce `inquiry=`,
  `ticker=` and `service=`.
- The leases are 30 days for knowledge and reports, and one hour for signals, task requests, orders and
  inquiries.
- `Finding.kind` is one of `post, news, filing, fundamental, option, price, entity, digest, web,
  execution, budget-exhausted`. Every finding has at least one `Source`, and an `about` list of `Ref`s
  that always includes `Ref.ticker(ticker)`.
- Large text goes through the normal `write`; the block exchange carries payloads over 64 KiB.

## 5. Services

A service is one `@SpaceTake` on the `tasks` space for its request type, and `Services.ALL` names them
all. A service looks like this:

```java
@AgentSpec(name = "x-search", description = "...")           // @SpaceAgent on Spring/Micronaut
public class XSearch {
    @SpaceRef(Hall.KNOWLEDGE) Space knowledge;                // or take the Space from the facade in the constructor
    @SpaceTake(space = Hall.TASKS, lease = "5m", pollTimeout = "300ms",
               resultSpace = Hall.KNOWLEDGE, resultLease = "30d", description = "...")
    public ServiceDone search(XSearchRequest request) {
        String context = Recall.context(assets, request.ticker(), null);   // ask the graph first (section 6)
        String answer = model(Scripted.marker("summarize", request.ticker()) + context + "\n" + prompt);
        ... write Finding/Entity/Relation entries to knowledge with Tags.of(...) ...
        return new ServiceDone(request.inquiryId(), request.ticker(), "x-search", count, Instant.now());
    }
}
```

The `ServiceDone` return is both the take's result and the part the join counts. Every gather service
returns exactly one `ServiceDone` into `knowledge`, even when it wrote nothing (findings = 0).

**Bids.** `tasks` is an AUCTION space, so every peer that takes from it carries exactly one
`@BidFunction(space = tasks) double bid(Object request)`, on one of its home services. The auction allows
one bid function per space per peer. It returns `Bids.bid("<vendor>", request)` from `common`: the
vendor's list price per token, times the service's expected tokens, times a fit factor. The fit factor is
1 for the vendor's home services and 3 for a service it also offers. gpt also offers `social-sentiment`
(agent `social-sentiment-gpt`), so that auction has two bidders, and grok's home bid wins while grok is
up. The peer's space writer issues each take result (`<peer>/app` on every starter-built peer), so a test
identifies the taker by the issuer's peer id. The report-phase services return their product (`Dossier`,
`Deck`, `Chart`) into `reports`.

| Service | Peer | Writes (level 0 from `Fixtures.of(ticker)`) |
|---|---|---|
| x-search | grok | one `Finding(kind=post)` per fixture post, source = the post URL, about = ticker + company; with `XAI_API_KEY` set it asks X itself through Grok's Live Search (`grok/LiveSearch.java`) and writes one finding sourced by the posts it cited |
| social-sentiment | grok | a `SentimentScore` to `signals`; contributes the score to `Hall.sentimentEpoch(inquiryId)` through `@CapabilityRef AggregateClient` (`start(epochId, score)`); one `Finding(kind=post)` summarizing |
| buzz | grok | one `Finding(kind=post)` with mentions and velocity |
| filings | gpt | one `Finding(kind=filing)` per fixture filing (source = filing URL, titled with its form and item, such as `8-K Item 5.02`); a `Relation` for each fixture relation with predicate in {ceo, cfo, chair} whose officer a filing names, cited to that filing alone |
| fundamentals | gpt | one `Finding(kind=fundamental)` with the ratios |
| options-chain | gpt | one `Finding(kind=option)` with IV, put/call, unusual activity |
| chart (report phase) | gpt | a `Chart` (SVG line of fixture prices) into `reports` |
| entity-lookup | claude | one `Entity` per fixture person and the company (facts from the fixture), every fixture `Relation`, one `Finding(kind=entity)` |
| document-digest | claude | one `Finding(kind=digest)` per claim the model returns (`digest` task JSON: `claims[]{claim, source}`) |
| report (report phase) | claude | the `Dossier` (section 8) into `reports` |
| deck (report phase) | claude | the `Deck` into `reports` |
| web-search | search | one `Finding(kind=web)` per fixture web result; live, an MCP server when one is configured |

At level 0 a service builds its findings from the fixture. It still makes one model call with the
right marker, so each run exercises the model service, lease renewal and usage.

## 6. The assets

- **vectors** (gpt): a Spring AI `SimpleVectorStore` over a deterministic hashing `EmbeddingModel` with
  no key, or over OpenAI embeddings with a key. `agentspaces.springai.vector-store` serves it
  (`enabled: true, space: data, asset: vectors, freshness: 5m`). A `@SpaceNotify` on `knowledge` adds each
  `Finding` and `Entity` as a `Document`, with the metadata inquiryId, ticker, kind, service and entryId.
- **graph** (Clojure): an `AssetCard` named `graph`, served through `ConnectorRuntime` on the `data`
  space. The query parameter `q` selects a named query, and rows are string maps:

| `q` | Parameters | Row columns |
|---|---|---|
| facts | kind, name | attribute, value, source, asOf |
| neighbors | kind, name, depth (default 1) | subject, predicate, object, confidence, source (subject/object as `kind:name`) |
| path | from, to (`kind:name`), maxDepth (default 4) | step, subject, predicate, object |
| timeline | ticker, since (optional ISO instant) | asOf, kind, text, source, service |
| coverage | ticker (or inquiryId) | service, findings, newest (ISO instant), oldest |
| contradictions | ticker | subject, a, b, sourceA, sourceB |
| datalog | query (EDN), args | the query's columns; refused unless `SUPERFRIENDS_GRAPH_RAW=true` |

The graph card's freshness is 5 seconds. Its queries run in memory, and a longer result lease would hand
a repeat inquiry the empty coverage answer of the inquiry before it.

Both assets use the `Assets` client in `common`, which sits on `DataQueryClient`. `Recall.context` and
`Recall.freshServices` are its two uses. A missing asset answers empty at once.

## 7. The chair (planner)

1. A `@SpaceNotify(space = inquiries)` on `Inquiry` lists the gather services that have a live card, with
   `Cards.anyConsumer(discovery, requestType)` from `common`. A card's `consumes` entries are schema
   names of the form `<class>#v1`, so an exact class-name match never hits. The chair drops the services
   that `Recall.freshServices` reports as fresh within `maxAgeMinutes`, unless the service is perishable
   (`Services.Spec.perishable()`). x-search, social-sentiment and buzz are perishable and run on every
   inquiry, so a repeat inquiry always has something to vote on. The chair writes one request per
   remaining service to `tasks` (tagged, one-hour lease), and writes `EvidenceExpected(inquiryId, ticker,
   n, names)` to `knowledge`. When no service is available, it writes `InquiryClosed(outcome =
   "abandoned")` to `reports`.
2. `@SpaceJoin(space = knowledge, key = "inquiryId", mode = LEASED, settle = "5s", resultSpace = inquiries,
   parts = {@Part(EvidenceExpected.class), @Part(value = ServiceDone.class, countedBy = "EvidenceExpected.services"),
   @Part(value = SentimentEstimate.class, optional = true)})` returns `EvidenceJoined`.
3. `@Propose(space = inquiries, vote = votes, prefix = Hall.POSITION_PREFIX, key = "inquiryId",
   options = {buy, sell, hold}, quorum = 3, lease = "30m")` runs on `EvidenceJoined`. The question string
   is `"ticker=<T>;inquiry=<id>;findings=<n>;sentiment=<v>"`, so a ballot agent can parse it.
4. `@OnEstimate(prefix = Hall.SENTIMENT_PREFIX, settle = "PT8S", tolerance = 0.01, resultSpace = knowledge)`
   writes `SentimentEstimate`, and looks the ticker up from the `Inquiry`.
5. `@OnDecision(space = votes, prefix = Hall.POSITION_PREFIX, resultSpace = orders, resultLease = "1h")`
   handles the outcome:
   - For hold, it writes the report-phase requests (chart and report; the deck follows the dossier, item
     7) to `tasks` and returns null.
   - For buy or sell, it returns `Approval(approvedBy = "simulated-operator")` as the result. When
     `SUPERFRIENDS_OPERATOR=console`, it writes a `DeskWindow(stage = "approval")` leased for the vote's
     lease and returns null, and the operator's `Approval` is the event the next step reacts to.
   - A `@SpaceNotify(space = orders)` on `Approval` returns `TradeOrder(instrument = "shares", quantity =
     100, decisionId = proposalId)` once per decision; a second approval finds the order and returns null.
     It also writes a `DeskWindow(stage = "fill")` leased for `superfriends.chair.fill-wait` (20 s).
   - A `@SpaceNotify` on `Fill`, or a `@SpaceNotify(on = EXPIRED)` on either `DeskWindow`, writes the chart
     and report requests once. The dossier waits for the fill, and the window's lapse lets the chair
     write the dossier without a position when no fill comes.

   Nothing in the desk blocks or polls (section 9).
6. `@SpaceReduce(space = orders, key = "ticker", name = "position", accumulatorLease = "30d")` folds each
   `Fill` into the `PositionBook`.
7. A `@SpaceNotify(space = reports)` on `Dossier` writes `InquiryClosed(outcome = "decided" or "held",
   summary)` to `reports`.
8. The planner runs the console (`agentspaces.console.enabled: true`, port from the environment,
   `command.enabled: true`, token `superfriends-operator`). It offers three commands: `open-inquiry`
   (ticker, question), `ask-hall` (query, kind, name or ticker), which answers from `Assets`, and
   `approve` (inquiryId). A `ConsoleViewCustomizer` is optional.

## 8. Ballots and the dossier

Each vendor peer binds one ballot agent named `Hall.ANALYST_<VENDOR>`:

```java
@Ballot(space = Hall.VOTES, prefix = Hall.POSITION_PREFIX, lease = "30m")
public String vote(VoteCapability.Proposal proposal)
```

The ballot agent parses the ticker and inquiry from the question. It gathers the inquiry's findings
(`knowledge.readAll(Template.of(Finding.class).where("inquiryId", eq(id)), 500)`) and
`Recall.context(assets, ticker, question)`, and calls its model with `Scripted.marker("thesis", ticker)`.
It parses `{position, rationale, conviction}` with `Json`, writes a `Thesis(author = agent name)` to
`knowledge`, and returns the position. When it cannot parse the answer, it returns `hold`.

claude's `report` service writes the dossier in Markdown. The dossier opens with the inquiry's question,
followed by these sections:

- **Decision**, from `VoteClient.decision(positionId)`: the winner and tally, the dissenting theses, the
  paper fill when this inquiry made the last one, and the fixture the data comes from.
- **Summary**, which the model writes.
- **Theses**: every `Thesis` for the inquiry.
- **Evidence**: one bullet per distinct text, listing every finding, service and source that reported
  it. The summary leaves out findings that repeat it.
- **Position**: the `PositionBook`, if there is one.
- **Sentiment**: the estimate.
- **Sources**.

The report service generates every section except the Summary from the space. The dossier's
`findingIds` are the knowledge entry ids it read with `readAllEntries`.

## 9. The desk (ordered log) and approval

The orders space is ORDERED across `planner`, `gpt` and `claude`, with no configured member list. Each of
those peers forms the desk in three steps:

1. It binds a volunteer agent named `Hall.DESK_<PEER>`: an `@AgentSpec` with a harmless
   `@SpaceNotify(space = orders)` on `Fill` that logs.
2. On a background thread, it calls `Rendezvous.formDesk(group, identity, "executor-<peer>", Hall.DESKS,
   Duration.ofSeconds(90))`.
3. Only then does it bind its executor:

```java
@OrderedTake(space = Hall.ORDERS, lease = "30s", pollTimeout = "2s", resultLease = "1h")
public Fill execute(TradeOrder order)   // price = Fixtures.of(ticker).lastPrice(), filledBy = peer name, logIndex = the commit index once this peer's log applied the claim (DeskLog)
```

The peer binds the executor through the facade (`group.bind(agent)`), because the coordinator must be
registered before the binding, which a framework bean cannot guarantee. The volunteer may be a framework
bean. `Rendezvous.formDesk` holds takes under the orders space's registered writer name (`<peer>/app`
under the starters), because the binder refuses a coordinator whose holder differs from the writer.

Approval works in one of two ways. With `SUPERFRIENDS_OPERATOR=console`, the decision writes a leased
`DeskWindow(stage = "approval")` and returns nothing. The operator's `Approval`, from the console's
`approve` command or the analyst UI's button, is what the order reacts to, once per decision. In every
other case, the decision returns a simulated `Approval(approvedBy = "simulated-operator")`, and the same
reaction places the order.

The order's reaction also writes a `DeskWindow(stage = "fill")` leased for `superfriends.chair.fill-wait`
(20 s). The `Fill`, or the window's lapse, commissions the chart and the dossier. The dossier therefore
carries the position the decision produced when there is one, and the chair still writes it when there
is none (section 7 item 5). `PositionBook` records `lastInquiryId` and `lastFillBy`.

## 10. The tests in each module

Each module's test runs the peer in the same JVM at level 0, beside an observer. The observer is a
plain-Java `FleetRuntime` (`agentspaces-runtime`, a test dependency of every module) founded on a free
port with the twelve spaces, and the peer seeds from it. The peer reads `SUPERFRIENDS_BIND` and
`SUPERFRIENDS_SEEDS` as system properties or as environment variables. The observer writes requests and
reads results. For ballots, it proposes through `VoteClient` and waits for the `Thesis` and the ballot.
The tests assert by reading spaces and never inspect the agent. The fleet test runs the claude and graph
peers as their own JVMs, while their own module tests may run them in-process.

In the Spring peers, `SpringApplicationBuilder.properties(...)` sets defaults that rank below
`application.yaml`. An in-JVM test therefore overrides settings through the `SUPERFRIENDS_*` placeholder
names (as system properties or environment variables), or through `--key=value` command-line arguments.

## 11. Lessons from the build

**CPU over time.** An audit on 2026-10-11 found an hour-old fleet spending most of a core per peer on
Ed25519 at the wire layer. Two core behaviours caused it, and the core has since fixed both:

- The peer advertisement was flooded again on every 250 ms tick. It now goes out every 30 seconds, plus
  direct introductions and floods when something changes.
- Push-sum epochs were gossiped forever. They now go silent once settled, and the peer forgets them after
  an hour.

The usage sinks open an epoch per model per 30-second window, which is why the cost grew by the minute.
If a peer's CPU climbs over time again, take a flight recording (`jcmd <pid> JFR.start`) and count the
loopback packets (`netstat -ib`, interface `lo0`). CPU here is the frame rate times 0.4 ms.

**Startup and shutdown.**

- A non-web Spring Boot main returns once the context is up, and the fleet's threads are daemons, so the
  JVM would exit at once. Its cards would then linger for 15 minutes and fool every other peer. The gpt
  and planner mains block until the context closes.
- A peer that cannot reach its seed keeps trying. It retries a lost member's endpoints and dials its seeds
  again, backing off 5, 10, 20 and then 30 seconds, so the launch order does not decide whether the fleet
  forms. The launcher and run-demo.sh still start the seed first, so the demo's first inquiry does not
  wait on a retry.
- Cards carry a 15-minute TTL, and closing a peer does not revoke them. A stopped peer's card stays
  visible for up to 15 minutes, and a request written for it waits for a taker that is gone.

**Spaces and takes.**

- A taken (claimed) entry is invisible to reads, so a fire-once guard must never read its own output.
- Spaces are registered before the node ticks. The frameworks do this, and so does the plain runtime.
- A peer has one ordered log per group. It binds the volunteer, forms the desk, and then binds the
  executor.
- A settle window must be longer than the gap between the first and the last contribution.
- A service runs one task at a time per take loop, so at level 0 the model calls stay short, with no
  sleeps.
- `where` and `tags` annotation values are constants, so each routing value has its own class.
- A template names a concrete record type, so no agent subscribes to `ServiceRequest`.

**Frameworks.**

- Spring: the Jackson 2 BOM comes first, and the Spring AI OpenAI model is built by hand instead of by
  its starter.
- Micronaut: AOP can hide annotations, so agents carry no `@Transactional`-style proxies. Each peer runs
  one connector runtime. The module pins `jackson-annotations`, runs on JDK 25, and does not use QUIC.
- LangChain4j: the plain-Java peers use the same LangChain4j line that the Micronaut platform resolves.
  Its MCP module is `langchain4j-mcp`, with the transport class `StreamableHttpMcpTransport`.

## 12. Files (the content swarm)

The hall's files travel over the content swarm (`aspace:cap/content-swarm`) instead of inline in an
entry. A content root (a CIDv1) names each file, and a `Source` cites it as `swarm:<root>`
(`Source.swarm`, `Hall.SWARM_SCHEME`). The helpers are `common/Swarm`, which finds the group's swarm,
publishes and announces files, lists filings, and fetches and reads them, and `common/FilingDocuments`.

- **Who runs it.** gpt, claude and the planner set `agentspaces.content.enabled: true`, `piece-size:
  65536`, and a file store at `${SUPERFRIENDS_CONTENT_DIR:target/content}`. run-demo.sh sets
  `out/content/<peer>` and empties `out/content` before each run. The fleet test's observer and `Inquire`
  use a memory store, and the traffic audits leave the swarm off. grok, search and the graph do not run
  it. A peer without the swarm gets an empty `Swarm.of(group)` and falls back to the inline records.
- **Pieces.** Every hall file is published with 64 KiB pieces (`Hall.SWARM_PIECE_SIZE`), the smallest
  size the swarm allows, so a filing travels as several pieces.
- **Filings.** gpt's `FilingRoom` publishes every fixture filing when the peer is ready. Each file is
  named `<TICKER> <form> <section>.txt`, with media type `text/plain` and the attributes `kind=filing`,
  `ticker`, `form`, `section`, `url` (the EDGAR URL) and `publisher`. The bytes are
  `FilingDocuments.document(fixture, filing)`, which is deterministic, so a restart republishes the same
  root. The `filings` service cites the EDGAR URL and the file. `document-digest` lists the ticker's
  filings (`Swarm.filings`, waiting up to 5 seconds for the manifests), fetches each one (60 seconds),
  digests `FilingDocuments.narrative(bytes)`, and cites the file beside the claim's URL, titled with the
  filing's form and item. With no files, it digests the fixture excerpts.
- **The file pack.** `chart` (gpt) publishes `chart.svg` (`image/svg+xml`), and `report` and `deck`
  (claude) publish `dossier.md` and `deck.md` (`text/markdown`). Each file is announced with an
  `Artifact(inquiryId, ticker, kind, name, root, size, pieces, mediaType, publisher, asOf)` in `reports`,
  with a 30-day lease and the same tags as the record it accompanies. `kind` is one of `Hall.PACK`
  (`dossier`, `chart`, `deck`). The manifest carries the `kind`, `ticker`, `inquiry` and `publisher`
  attributes and the same 30-day lease.
- **The archive.** The planner's `Archive` (`@SpaceNotify` on `Artifact`) fetches every announced file, so
  both the author and the chair hold the pack. `Inquire` waits up to 60 seconds for the three
  announcements, fetches each file into `out/<inquiryId>/`, and prints which peers served it.
- **Tests.**
  - `GptAppTest` checks six filings in the swarm, that each filing finding cites its file, that a filing
    is several pieces and reads back whole, and that `chart.svg` equals the `Chart` record.
  - `ClaudePeerTest` has the observer publish the ACME filings, then checks that each digest finding
    cites the URL and the file, and that `dossier.md` and `deck.md` equal the records.
  - `FleetScenarioTest` checks that INQ-1's digests cite files, that the pack is announced, and that
    `dossier.md` equals the dossier. It then kills gpt and fetches an ACME filing whole, with every byte
    from claude and none from gpt.
