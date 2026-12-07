#!/usr/bin/env bash
# Interop desk demo: starts the two JVMs, asks the desk one support case, and prints the answer, the case's
# conversation (from Micronaut) and the topic cloud (from Groovy). Scripted models: no key, no tokens.
#
#   ./run-demo.sh                 build if needed, start both JVMs, ask case A-100, stop
#   ./run-demo.sh --watch         the same, then keep both JVMs up (history and topics stay on http)
#   ./run-demo.sh --no-build      skip the Maven build
#   ./run-demo.sh --case B-7 --text "My parcel never arrived; card 5500 0000 0000 0004"
#   ./run-demo.sh --simple        ask the same desk written in four lines instead of the graph desk
set -euo pipefail
cd "$(dirname "$0")"
ROOT="$(pwd)"
WATCH=0; BUILD=1; CASE=A-100; CUSTOMER=ana; DESK=interop-desk
TEXT="I was charged twice for order A-100. My card is 4111 1111 1111 1111; email me at ana@example.com."
while [ $# -gt 0 ]; do
  case "$1" in
    --watch) WATCH=1 ;;
    --no-build) BUILD=0 ;;
    --simple) DESK=interop-desk-simple ;;
    --case)
      [ $# -ge 2 ] || { echo "missing value for --case" >&2; exit 2; }
      CASE="$2"; shift ;;
    --text)
      [ $# -ge 2 ] || { echo "missing value for --text" >&2; exit 2; }
      TEXT="$2"; shift ;;
    *) echo "unknown option $1" >&2; exit 2 ;;
  esac
  shift
done
BASE=${INTEROP_DESK_PORT_BASE:-7710}
SPRING=$BASE; MICRONAUT=$((BASE+1)); CUSTOMER_PORT=$((BASE+2)); HTTP=${INTEROP_DESK_HTTP_PORT:-8711}
LOGS="$ROOT/out/logs"; mkdir -p "$LOGS"
PIDS=()

if [ "$BUILD" = 1 ]; then
  echo "building (mvn -q install -DskipTests) ..."
  mvn -q -ntp install -DskipTests
fi

classpath() { echo "$ROOT/$1/target/classes:$(cat "$ROOT/$1/target/classpath.txt")"; }
start_jvm() { # name module main args...
  local name=$1 module=$2 main=$3; shift 3
  # empty the logs before the JVM starts, so the wait below never reads the last run's ready line
  : >"$LOGS/$name.out"; : >"$LOGS/$name.log"
  java -Xmx512m -cp "$(classpath "$module")" "$main" "$@" >"$LOGS/$name.out" 2>"$LOGS/$name.log" &
  local pid=$!
  PIDS+=("$pid")
  # wait on the clock, failing fast if the JVM exits before becoming ready
  local deadline=$((SECONDS + 120))
  until grep -q '"ready":true' "$LOGS/$name.out" 2>/dev/null || [ "$SECONDS" -ge "$deadline" ]; do
    if ! kill -0 "$pid" 2>/dev/null; then
      echo "$name exited before ready; see out/logs/$name.out and out/logs/$name.log" >&2
      exit 1
    fi
    sleep 0.5 || true
  done
  grep -q '"ready":true' "$LOGS/$name.out" || { echo "$name did not start; see out/logs/$name.out and out/logs/$name.log" >&2; exit 1; }
  echo "  $name ready  $(grep '"ready":true' "$LOGS/$name.out")"
}
stop_all() {
  echo "stopping both JVMs"
  for pid in "${PIDS[@]:-}"; do [ -n "$pid" ] && kill "$pid" 2>/dev/null || true; done
  wait 2>/dev/null || true
}
trap stop_all EXIT

echo "JVM 1: Spring AI Agent (the desk), Embabel (the classifier), LangChain4j (the specialist), the model server"
start_jvm spring spring-desk ai.badmonkey.agentspaces.examples.interop.spring.SpringDesk "$SPRING"
echo "JVM 2: Micronaut (the history), Groovy (the topic cloud), Clojure (the guardrail)"
start_jvm micronaut micronaut-desk ai.badmonkey.agentspaces.examples.interop.micronaut.MicronautDesk "$MICRONAUT" "$SPRING" "$HTTP"

echo
echo "case $CASE from $CUSTOMER, to $DESK: $TEXT"
java -Xmx512m -cp "$(classpath fleet-test)" ai.badmonkey.agentspaces.examples.interop.customer.Customer \
  "$CUSTOMER_PORT" "$SPRING" "$CASE" "$CUSTOMER" "$TEXT" "$DESK" 2>"$LOGS/customer.log" \
  || { echo "the case did not finish; see out/logs" >&2; exit 1; }

pretty() { if command -v jq >/dev/null 2>&1; then jq .; else cat; echo; fi; }
echo
echo "the conversation, from Micronaut: GET http://127.0.0.1:$HTTP/cases/$CASE/history"
curl -sf --retry 5 --retry-delay 1 --retry-all-errors "http://127.0.0.1:$HTTP/cases/$CASE/history" | pretty
echo
echo "the topic cloud, from Groovy: GET http://127.0.0.1:$HTTP/topics"
curl -sf --retry 5 --retry-delay 1 --retry-all-errors "http://127.0.0.1:$HTTP/topics" | pretty

if [ "$WATCH" = 1 ]; then
  echo
  echo "both JVMs up; history at http://127.0.0.1:$HTTP/cases/$CASE/history, topics at http://127.0.0.1:$HTTP/topics; Ctrl-C to stop"
  wait
fi
