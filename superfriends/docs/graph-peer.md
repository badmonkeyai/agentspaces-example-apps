# The graph peer: the knowledge-graph asset

Written for: Clojure and DataScript developers reading or changing the `graph` peer.

The graph peer is the Clojure peer of the Superfriends fleet ([CONTRACT.md](../CONTRACT.md)
section 6, [PLAN.md](../PLAN.md) section 6.3). The [module README](../graph/README.md) has the
quick start, and [The analyst UI](graph-analyst-ui.md) covers the page it serves.

## The four verbs

- **Join.** `fleet/start` into the `superfriends` group (founding literal `superfriends-v1`,
  dev-local security, 250 ms tick) with all twelve hall spaces at a 200 ms settle. No agents
  bound, no AgentCard. Discovery is on, so the connector can publish its one `AssetCard`.
- **Persist.** The DataScript database lives on the `db` ref `graph` of the ref space `pdt`,
  through `agentspaces-datascript` (persistent data trees: the database as content-addressed
  nodes behind a named, versioned ref).
  - Each transaction writes the next head.
  - The indexes are content-addressed nodes in a pack store (`SUPERFRIENDS_GRAPH_STORE`, by
    default `~/.agentspaces/pdt/superfriends`).
  - A restart reads the head's root and tail instead of replaying the spaces. A graph restarted
    after its head lapsed continues from the version it retained (30 days).
- **Watch.** Subscriptions on `knowledge` (Finding, Entity, Relation, ServiceDone,
  SentimentEstimate, Thesis, EvidenceExpected), `signals` (SentimentScore), `votes`
  (VoteCapability Proposal, Ballot, Decision), `orders` (Fill, PositionBook, Approval), `reports`
  (Dossier, Deck, Chart, InquiryClosed) and `inquiries` (Inquiry).
  - On start, a reconcile of what each space holds transacts only the entries the database lacks.
  - Every entry becomes a DataScript transaction carrying provenance (`:prov/entry-id`,
    `:prov/issuer`, `:prov/as-of`).
  - An `EXPIRED` event retracts the entry's facts. Taken and completed entries stay: a `Fill` the
    planner's reduce consumes at once is still a dated fact the fleet saw.
- **Answer.** An `AssetProvider` (reified by interop into `agentspaces-connect-core`), served by a
  `ConnectorRuntime` on the `data` space as the asset `graph`. The `q` parameter selects the
  query; rows are string maps:

| `q` | Parameters | Row columns |
|---|---|---|
| facts | kind, name | attribute, value, source, asOf |
| neighbors | kind, name, depth (default 1), predicate (optional) | subject, predicate, object, confidence, source |
| path | from, to (`kind:name`), maxDepth (default 4) | step, subject, predicate, object |
| timeline | ticker, since (optional ISO instant) | asOf, kind, text, source, service |
| coverage | ticker (or inquiryId) | service, findings, newest, oldest |
| contradictions | ticker | subject, a, b, sourceA, sourceB |
| datalog | query (EDN), args (EDN vector) | the query's `:find` columns; refused unless `SUPERFRIENDS_GRAPH_RAW=true` |

## The graph

`resources/schema.edn` mirrors the wire records.

- Entities are keyed by `:entity/key` (`"kind:name"`), with facts as dated, sourced components.
- Relations are entities with ref-typed subject and object.
- Findings link to every entity in their `about` list.
- Theses, sentiment scores and estimates, proposals, ballots, decisions, fills, position books,
  dossiers and inquiries are dated facts linked to the ticker entity (`:about/ticker`) and, when
  known, the company (`:about/company`).
- One edge is derived: `company --ticker--> ticker`. It is upserted from every finding or entity
  that names both, and retracted with its last supporting entry, so `neighbors` from a ticker
  reaches the company's people.

Contradictions are deterministic and simple: theses of one inquiry with different positions, and
findings of one kind whose texts carry opposite sentiment words.

## Run settings

Defaults: bind `127.0.0.1:7806`, seeds `127.0.0.1:7801` (the planner). The same names are read as
system properties (`superfriends.bind`, `superfriends.seeds`) when the environment is silent.

## The tests

`clojure -M:test` runs three namespaces:

- `db_test` exercises the schema and the seven queries in-process.
- `integration_test` founds an observer peer on a free port and joins the graph peer from it. It
  writes a Finding and a Relation into `knowledge`, asks `coverage` and `neighbors` through
  `DataQueryClient` over the observer's `data` space, and lets a short-leased Finding expire.
- `web_test` checks the transit round trip in-process. Then it starts the same observer-plus-peer
  pair with the UI server on a free port, and asserts the page, `/api/health`, `/api/db` (same
  datom count), and a `tx` event on `/api/stream` after a transact. It also asserts that
  `POST /api/inquiries` and `POST /api/approvals` land in the observer's `inquiries` and `orders`
  spaces and come back into the db through the watch.

## Layout

```
deps.edn                         Clojure 1.11, agentspaces-clj, agentspaces-connect-core, superfriends-wire, DataScript,
                                 http-kit, transit-clj, datascript-transit, data.json
resources/schema.edn             the DataScript schema
resources/public/                index.html, css/app.css, js/main.js (the committed release bundle)
shadow-cljs.edn, package.json    the UI build; ./build-ui.sh = npm install + release
src/cljs/superfriends/ui/        the ClojureScript app: core (mount), state (mirror, stream), api, q (reads), graph (layout), views/*
src/superfriends/graph/core.clj  -main: join, watch, answer, serve the UI
src/superfriends/graph/web.clj   the http-kit server: static, /api/db, /api/stream, /api/inquiries, /api/approvals, /api/health
src/superfriends/graph/dev.clj   clojure -M:dev: a seeded observer + the peer + the UI, for a manual look
src/superfriends/graph/fleet.clj the fleet/start config (env + system properties)
src/superfriends/graph/watch.clj subscriptions, replay, event handling
src/superfriends/graph/db.clj    schema loading, one transact fn per record, retraction
src/superfriends/graph/queries.clj the seven named queries
src/superfriends/graph/connect.clj AssetProvider reify + ConnectorRuntime (the interop wrapper)
test/superfriends/graph/         db_test, integration_test, web_test, run_tests
```

Note: the installed `agentspaces-clj` 0.2.0 jar predates `space/read-entries` and the
`:tags`/`:details` keys of `space/notify!`, so `watch.clj` makes those two calls by interop
(`Space.readAllEntries`, `SpaceEvent.details`). They can move to the library once the newer
bindings are installed.
