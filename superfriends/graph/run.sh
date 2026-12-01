#!/bin/sh
# The graph peer: join the superfriends fleet, watch the hall, serve the `graph` asset.
# SUPERFRIENDS_BIND (default 127.0.0.1:7806), SUPERFRIENDS_SEEDS (default 127.0.0.1:7801) and
# SUPERFRIENDS_GRAPH_HTTP_PORT (the analyst UI, default 7893; 0 switches it off).
cd "$(dirname "$0")" && exec clojure -M -m superfriends.graph.core "$@"
