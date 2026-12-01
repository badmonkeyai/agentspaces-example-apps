# superfriends `graph`: the knowledge-graph asset

**The Clojure peer of the Superfriends example**, for Clojure developers who want to see an AgentSpaces asset peer on DataScript. It joins the fleet with no agents, watches the hall's spaces, turns every entry into a dated, sourced DataScript fact, and answers named graph queries (facts, neighbors, timeline, coverage, contradictions) as the `graph` asset. It also serves an analyst UI in the browser.

## Quick start: test and run the graph peer

You need JDK 21 or newer and the Clojure CLI. The peer reads `superfriends-wire` 0.7.0 from `~/.m2`, so install it once from the project root, then come back:

```
cd ..                                       # the superfriends directory
mvn -q -ntp install -DskipTests -pl wire
cd graph
```

Then test and run the peer:

```
clojure -M:test                # the db queries, an observer-plus-peer round trip, and the web routes
./run.sh                       # clojure -M -m superfriends.graph.core
SUPERFRIENDS_BIND=127.0.0.1:7806 SUPERFRIENDS_SEEDS=127.0.0.1:7801 SUPERFRIENDS_GRAPH_HTTP_PORT=7893 ./run.sh
```

Run on its own, the peer listens on `127.0.0.1:7806`, seeds from the planner on `127.0.0.1:7801`, and serves the analyst UI at `http://127.0.0.1:7893/`. For a look without the rest of the fleet, `clojure -M:dev` starts a seeded stand-in fleet beside it and prints the URL. If the peer dies with a `ClassNotFoundException`, refresh the cached classpath with `clojure -Sforce -Spath > /dev/null`.

## What it is

- **Join** the `superfriends` group with all twelve hall spaces, no agents, one `AssetCard`.
- **Persist** the DataScript database on a versioned ref through `agentspaces-datascript`, so a restart reads its head instead of replaying.
- **Watch** six spaces and transact every entry with its provenance; an expired entry retracts its facts.
- **Answer** seven named queries as the `graph` asset on the `data` space, and serve the analyst UI.

## Add it to your build

The peer is a deps.edn project, not a Maven module. Its key coordinates:

```clojure
ai.badmonkey.agentspaces/agentspaces-clj            {:mvn/version "0.7.0"}
ai.badmonkey.agentspaces/agentspaces-datascript     {:mvn/version "0.7.0"}
ai.badmonkey.agentspaces/agentspaces-connect-core   {:mvn/version "0.7.0"}
ai.badmonkey.agentspaces.examples/superfriends-wire {:mvn/version "0.7.0"}
datascript/datascript                               {:mvn/version "1.8.1"}
http-kit/http-kit                                   {:mvn/version "2.8.1"}
```

The UI is ClojureScript built with shadow-cljs (`./build-ui.sh`); the release bundle is committed, so running needs no node.

## Where to read next

1. **[The graph peer in depth](../docs/graph-peer.md)**: the four verbs, the query table, the schema, the tests and the source layout.
2. **[The analyst UI](../docs/graph-analyst-ui.md)**: run, build, routes and views.
3. **[Superfriends](../README.md)** and **[the documents](../docs/README.md)**: the whole fleet, the demo, and the limits.
4. **The peers it talks to**: the [planner](../planner/README.md) (the seed, which asks for coverage), and [grok](../grok/README.md), [gpt](../gpt/README.md) and [claude](../claude/README.md), which recall from the graph before every model call.

## License

Apache License 2.0, Copyright 2026 Bad Monkey, Inc. See [LICENSE](../LICENSE) and [NOTICE](../../NOTICE).
