# The search peer: the newcomer

Written for: developers who want to see a service join a running fleet, and anyone changing the `search` peer.

The search peer is plain Java on `agentspaces-runtime`, with no model of its own and one service,
`web-search`. It joins a fleet already at work: it is the set piece of [PLAN.md](../PLAN.md)
section 7.4. The [module README](../search/README.md) has the quick start.

## What happens when it joins

With an inquiry running, this peer starts, seeds from the planner, and publishes the `web-search`
card (consumes `WebSearchRequest`, produces `ServiceDone`). Then:

- the running chair lists it on its next inquiry;
- the Spring AI tool loop on `gpt` gains `fleet_web-search_WebSearchRequest` at its next card
  refresh;
- the LangChain4j tool providers on `grok` and `claude` see it by construction.

Stop the peer and the card lapses by its TTL; the tool disappears.

What this module proves, in one sentence: a service added to a live fabric needs no registry, no
restart and no configuration change on any other peer. The request type is the address, and the
card is the registration.

## Layout

| File | What |
|---|---|
| `SearchApp` | the main class: starts the peer, serves until Ctrl-C |
| `SearchPeer` | the `FleetRuntime` from `search.yaml` with bind and seeds overridden from the environment, and the service bound |
| `WebSearch` | the `web-search` service: `@SpaceTake` on `tasks` for `WebSearchRequest`, findings into `knowledge`, one `ServiceDone` back |
| `Searcher`, `FixtureSearcher`, `McpSearcher` | where the results come from: the fixture at level 0, an MCP web-search server when configured |
| `search.yaml` | the twelve spaces, `dev-local`, tick 250 ms, settle 200 ms, bind 127.0.0.1:7805, seed 127.0.0.1:7801 |

With the planner up on 127.0.0.1:7801 the peer joins it, and the console's cards panel shows
`web-search` within a card refresh. `mvn -q -ntp exec:java` runs the same main class.

## Settings

Each is read as a system property first (`-DSUPERFRIENDS_BIND=...`) and the environment second.

| Setting | Default | What |
|---|---|---|
| `SUPERFRIENDS_BIND` | `127.0.0.1:7805` | host:port this peer listens on |
| `SUPERFRIENDS_SEEDS` | `127.0.0.1:7801` | comma-separated host:port list of peers to join through (the planner) |
| `SUPERFRIENDS_SEARCH_MCP_URL` | unset | when set, the streamable-HTTP MCP endpoint of a web-search server; unset means level 0, fixtures only, no network |
| `SUPERFRIENDS_SEARCH_MCP_TOOL` | `brave_web_search` | the tool to call on that server with `{"query": ...}` (Tavily's is `tavily-search`) |

## What the service writes

For a `WebSearchRequest(inquiryId, ticker, query)` taken from `tasks`:

- **Level 0**: one `Finding(kind=web)` per web result in `Fixtures.of(ticker).web()`, text
  `title: snippet`, source the result's URL, `about` the ticker and the company. All go into
  `knowledge` with a 30-day lease and tags `inquiry=`, `ticker=`, `service=web-search`.
- **Live**: one call to the configured MCP tool through LangChain4j's MCP client
  (`dev.langchain4j.mcp.client.DefaultMcpClient` over
  `dev.langchain4j.mcp.client.transport.http.StreamableHttpMcpTransport`, `langchain4j-mcp`
  1.20.0-beta30, the MCP module of the 1.20.0 line), and the tool's text as one
  `Finding(kind=web)` sourced by the server URL. A failed call is logged and answered from the
  fixture, so the service still completes.
- **In both modes** the take's result is exactly one
  `ServiceDone(inquiryId, ticker, "web-search", findings, asOf)` into `knowledge`, tagged the same
  way: the counting part of the chair's `@SpaceJoin`.

## The test

`SearchPeerTest` founds an observer `FleetRuntime` on a free port with the twelve spaces, and
starts the search peer in the same JVM, seeded from it. From the observer it:

1. awaits the `web-search` card;
2. writes `WebSearchRequest("INQ-T1", "ACME", "ACME news")` to `tasks`;
3. reads back one `ServiceDone` with `findings = 2`, and two `web` findings tagged
   `inquiry=INQ-T1` whose sources are the two fixture URLs;
4. checks the taken request is gone.

A second test checks the YAML defaults and the overrides.

Two things to know when reading it:

- A card's `consumes` names the schema as the record's class name plus a version,
  `...WebSearchRequest#v1`. So a lookup by request type matches `startsWith(name + "#")`, not
  `contains(name)`.
- The card lapses by TTL only. The binder stamps fifteen minutes on every card and the runtime
  re-publishes every five; a closing peer sends no revocation. So the lapse after `close()` is not
  asserted (it would take fifteen minutes); the test asserts the TTL the planner will wait for
  instead.
