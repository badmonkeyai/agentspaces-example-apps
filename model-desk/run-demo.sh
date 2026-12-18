#!/usr/bin/env bash
# Model desk demo: three JVMs and a handful of plain peers play the four moments of
# docs/systems-engineering/demos/model-desk/PLAN.md, print what happens, and write out/measurements.json.
# Scripted models: no key, no tokens. Ports 7721-7726 (enterprise-platform/docs/PORTS.md).
#
#   ./run-demo.sh                      build if needed, play all four moments (about 3 minutes), stop
#   ./run-demo.sh --no-kill            skip moment 1 (its kill waits out the one-minute take lease)
#   ./run-demo.sh --approve-after 3s   how long the "person" takes to decide (default 10s)
#   ./run-demo.sh --watch              keep the JVMs up at the end
#   ./run-demo.sh --approve-by-role    warrants on: a holder of the refund-lead role approves, no desk
#   ./run-demo.sh --no-build           skip the Maven build
set -euo pipefail
cd "$(dirname "$0")"
ROOT="$(pwd)"
BUILD=1; ARGS=()
while [ $# -gt 0 ]; do
  case "$1" in
    --no-build) BUILD=0 ;;
    --no-kill|--watch|--approve-by-role) ARGS+=("$1") ;;
    --approve-after)
      [ $# -ge 2 ] || { echo "missing value for --approve-after" >&2; exit 2; }
      ARGS+=("$1" "$2"); shift ;;
    *) echo "unknown option $1" >&2; exit 2 ;;
  esac
  shift
done
mkdir -p "$ROOT/out/logs"; rm -f "$ROOT"/out/logs/*.log

if [ "$BUILD" = 1 ]; then
  echo "building (mvn -q install -DskipTests) ..."
  mvn -q -ntp install -DskipTests
fi

exec java -Xmx512m -cp "$ROOT/fleet-test/target/classes:$(cat "$ROOT/fleet-test/target/classpath.txt")" \
  ai.badmonkey.agentspaces.examples.modeldesk.peers.Demo "${ARGS[@]+"${ARGS[@]}"}"
