#!/usr/bin/env bash
# Superfriends demo: brings the fleet up peer by peer, opens an inquiry, prints the dossier, and
# collects the inquiry's files (dossier.md, chart.svg, deck.md) from the content swarm into out/<inquiryId>/.
#
#   ./run-demo.sh                 build if needed, start planner/gpt/claude/grok/graph, run one ACME inquiry, stop
#   ./run-demo.sh --watch         the same, then keep the fleet up (console at http://localhost:7890/)
#   ./run-demo.sh --join-search   also start the late-joining web-search peer before the inquiry
#   ./run-demo.sh --ticker NIMBUS --question "Is the CFO departure a reason to sell?"
#   ./run-demo.sh --no-build      skip the Maven build
#   XAI_API_KEY=... OPENAI_API_KEY=... ANTHROPIC_API_KEY=... ./run-demo.sh    live models, one key at a time is fine
#
# Nothing here is investment advice; the paper book is not a brokerage.
set -euo pipefail
cd "$(dirname "$0")"
ROOT="$(pwd)"
WATCH=0; BUILD=1; JOIN_SEARCH=0; TICKER=ACME; QUESTION="What is the street saying about ACME ahead of earnings, and should we hold?"
while [ $# -gt 0 ]; do
  case "$1" in
    --watch) WATCH=1 ;;
    --no-build) BUILD=0 ;;
    --join-search) JOIN_SEARCH=1 ;;
    --ticker) TICKER="$2"; shift ;;
    --question) QUESTION="$2"; shift ;;
    *) echo "unknown option $1"; exit 2 ;;
  esac
  shift
done
BASE=${SUPERFRIENDS_PORT_BASE:-7800}
CONSOLE_PORT=${SUPERFRIENDS_CONSOLE_PORT:-7890}
SEED="127.0.0.1:$((BASE+1))"
LOGS="$ROOT/out/logs"; mkdir -p "$LOGS"
# Every peer re-announces the files its store holds when it starts, and the filing room republishes the
# fixture filings each run, so a store left by an earlier run would put old filings beside the new ones.
# Each run starts with empty stores; the inquiry's files stay in out/<inquiryId>/.
rm -rf "$ROOT/out/content"
PIDS=()

if [ "$BUILD" = 1 ]; then
  # install, not package: the graph peer (Clojure) reads superfriends-wire from ~/.m2.
  echo "building (mvn -q install -DskipTests) ..."
  mvn -q -ntp install -DskipTests
fi

start_java() { # name module main bind
  local name=$1 module=$2 main=$3 bind=$4
  local cp="$ROOT/$module/target/classes:$(cat "$ROOT/$module/target/classpath.txt")"
  # Each peer keeps its content-swarm pieces in a file store of its own under out/content/.
  ( cd "$ROOT/$module" && SUPERFRIENDS_BIND="$bind" SUPERFRIENDS_SEEDS="$SEED" SUPERFRIENDS_CONSOLE_PORT="$CONSOLE_PORT" \
      SUPERFRIENDS_CONTENT_DIR="$ROOT/out/content/$name" exec java -Xmx512m -cp "$cp" "$main" ) >"$LOGS/$name.log" 2>&1 &
  PIDS+=($!); echo "  $name  on $bind  (log out/logs/$name.log)"
}
GRAPH_UI_PORT=${SUPERFRIENDS_GRAPH_HTTP_PORT:-7893}
start_graph() {
  ( cd "$ROOT/graph" && SUPERFRIENDS_BIND="127.0.0.1:$((BASE+6))" SUPERFRIENDS_SEEDS="$SEED" SUPERFRIENDS_GRAPH_HTTP_PORT="$GRAPH_UI_PORT" exec clojure -M -m superfriends.graph.core ) >"$LOGS/graph.log" 2>&1 &
  PIDS+=($!); echo "  graph  on 127.0.0.1:$((BASE+6))  analyst UI http://localhost:$GRAPH_UI_PORT/  (log out/logs/graph.log)"
}
stop_all() {
  echo "stopping the fleet"
  for pid in "${PIDS[@]:-}"; do [ -n "$pid" ] && kill "$pid" 2>/dev/null || true; done
  wait 2>/dev/null || true
}
trap stop_all EXIT

echo "starting the fleet (seed $SEED, console http://localhost:$CONSOLE_PORT/ token superfriends-operator)"
start_java planner planner ai.badmonkey.agentspaces.superfriends.planner.PlannerApp "$SEED"
# A peer that cannot reach its seed keeps retrying with a backoff, but the first inquiry should not wait on a retry: wait for the planner to listen.
for i in $(seq 1 120); do (exec 3<>/dev/tcp/127.0.0.1/$((BASE+1))) 2>/dev/null && break; sleep 0.5; done
start_java gpt gpt ai.badmonkey.agentspaces.superfriends.gpt.GptApp "127.0.0.1:$((BASE+2))"
start_java claude claude ai.badmonkey.agentspaces.superfriends.claude.ClaudeApp "127.0.0.1:$((BASE+3))"
start_java grok grok ai.badmonkey.agentspaces.superfriends.grok.GrokApp "127.0.0.1:$((BASE+4))"
if command -v clojure >/dev/null 2>&1; then start_graph; else echo "  (no clojure CLI: the graph peer is skipped; recall will run every service)"; fi
if [ "$JOIN_SEARCH" = 1 ]; then start_java search search ai.badmonkey.agentspaces.superfriends.search.SearchApp "127.0.0.1:$((BASE+5))"; fi

echo "waiting 45s for cards and the desk ..."
sleep 45
echo "opening an inquiry about $TICKER"
CP="$ROOT/fleet-test/target/classes:$(cat "$ROOT/fleet-test/target/classpath.txt")"
java -cp "$CP" ai.badmonkey.agentspaces.superfriends.fleet.Inquire "$TICKER" "$QUESTION" "$SEED" 300 || echo "the inquiry did not finish; see out/logs"

if [ "$WATCH" = 1 ]; then
  echo "fleet up; console at http://localhost:$CONSOLE_PORT/ ; analyst UI at http://localhost:$GRAPH_UI_PORT/ ; Ctrl-C to stop"
  wait
fi
