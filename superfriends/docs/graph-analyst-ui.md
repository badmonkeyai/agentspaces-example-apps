# The analyst UI

Written for: analysts and ClojureScript developers using or changing the graph peer's web page.

The analyst UI is a single-page ClojureScript app that the graph peer serves itself. It mirrors
the peer's DataScript database into the browser (one full fetch, then every transaction over
Server-Sent Events). It lets an analyst open inquiries like a chat, explore what the hall knows,
and query the store with Datalog.

The peer stays an asset peer: no agent card, no console. Opening an inquiry or approving a
decision is a plain space write. [The graph peer](graph-peer.md) covers the peer itself.

## Run

- `./run.sh` serves it on `SUPERFRIENDS_GRAPH_HTTP_PORT` (default `7893`; `0` or `-1` switches the
  server off; the system property `superfriends.graph.http-port` is read when the environment is
  silent).
- It binds `127.0.0.1` unless `SUPERFRIENDS_GRAPH_HTTP_BIND` says otherwise.
- The release bundle `resources/public/js/main.js` is committed, so running needs no node.

For a look without the rest of the fleet, `clojure -M:dev` founds a seeded observer on a free
port, joins the graph peer from it, and prints the URL. Nothing answers the inquiries you open
there; they land in the observer's `inquiries` space, which is the point of a stand-in.

```
SUPERFRIENDS_GRAPH_HTTP_PORT=7893 clojure -M:dev &
curl http://127.0.0.1:7893/api/health      # {"peer":..,"members":1,"datoms":352}
curl http://127.0.0.1:7893/api/db | head -c 200
curl http://127.0.0.1:7893/                # the page
open http://127.0.0.1:7893/
```

## Build

`./build-ui.sh` runs `npm install` and `npx shadow-cljs release app` (shadow-cljs 3.5.5, reagent
2.0.1, datascript 1.7.8, datascript-transit 0.3.0, transit-cljs 0.8.280, react 19.3, marked 18.1).

- `npx shadow-cljs watch app` is the dev loop. It writes a dev bundle with a `cljs-runtime/`
  directory next to `main.js`; rebuild the release before committing.
- Sources are under `src/cljs/superfriends/ui/`, outside the JVM `:paths`.

## Routes

| Route | What |
|---|---|
| `GET /`, `/index.html`, `/js/*`, `/css/*` | the page and its static files from `resources/public` |
| `GET /api/db` | the whole DataScript db as `application/transit+json` (`datascript-transit`; `java.time.Instant` travels as transit `m`, a `js/Date` in the browser) |
| `GET /api/stream` | Server-Sent Events: one `tx` event per transaction, data = transit of `{:tx-data [[:db/add e a v] [:db/retract e a v] ...]}` with the server's entity ids, so the mirror stays aligned; nothing on connect; a `: ping` comment every 15 s |
| `POST /api/inquiries` | `{"ticker","question","maxAgeMinutes"}` → writes `Inquiry(INQ-<base36 stamp>, ticker, question, maxAgeMinutes, "", "graph-ui", now)` into `inquiries` (1 h lease, tags inquiry/ticker/service=graph-ui); returns `{"inquiryId","ticker","entryId"}` |
| `POST /api/approvals` | `{"inquiryId"}` → writes `Approval(id, "position:"+id, "graph-ui", now)` into `orders` (1 h, tags inquiry, ticker when the graph knows it) |
| `GET /api/health` | `{"peer","members","datoms"}` |

## Views

The views sit in a left nav, with a dark theme in plain CSS (`resources/public/css/app.css`).

1. **Ask**: ticker, question, Open. Below, every inquiry in the db, newest first (the ones opened
   in this session marked). Each is a card with the question and opener, expected vs done
   services (`EvidenceExpected`/`ServiceDone`), the running finding count and sentiment estimate,
   the theses with position and conviction, the decision with tally and ballots, the approval (or
   an **Approve** button when a decision has none), the position book line, the closing outcome,
   and a link to the dossier. All of it updates live from the mirror.
2. **Timeline**: every dated record for a ticker (findings, scores, estimates, proposals, theses,
   ballots, decisions, approvals, fills, positions, dossiers, decks, charts, inquiries), sorted by
   asOf with its service and source link.
3. **Graph**: the entity graph for a ticker (or all). Nodes are coloured by kind, edges labelled
   by predicate, in a small force layout (`ui.graph`, no d3). Click a node for its facts with
   sources, its relations and the findings about it.
4. **Entities**: a table of entities with kind, fact, relation and finding counts; click to drill
   down.
5. **Dossiers**: the dossiers, one rendered as Markdown (`marked`), with the inquiry's deck
   markdown and chart SVG inline when present.
6. **Query**: a Datalog box with saved examples (relations, coverage per service, contradicting
   theses, who voted what, the position book), a result table, errors inline. This runs against
   the browser's mirror with DataScript, so the peer's `SUPERFRIENDS_GRAPH_RAW` gate on the
   `datalog` asset query is not involved.
7. **The header**: peer id, member count, datom count (from `/api/health` every 10 s, and the
   mirror's own count), the stream state, and a link to the planner's console
   (`http://localhost:7890/` by default; set `data-console` on the root element in `index.html`
   or pass `?console=http://host:port/`).

## Limits

This is a demo surface:

- the raw datoms, issuer ids included, go to the browser;
- the two write routes have no authentication (hence the loopback bind);
- the stream has no resume: a dropped connection refetches the whole db;
- the layout runs on the main thread and is sized for a few hundred entities.
