#!/bin/sh
# Copyright 2026 Bad Monkey, Inc. Apache-2.0.
set -eu
lab_dir=$(CDPATH= cd -- "$(dirname -- "$0")" && pwd)
workspace_dir=$(dirname -- "$(dirname -- "$lab_dir")")
console_dir=${SCIENCELAB_CONSOLE_DIR:-"$workspace_dir/agentspaces-groovy/console"}
if [ ! -f "$console_dir/target/runtime-classpath.txt" ]; then
  echo "Build agentspaces-groovy first: mvn -B -ntp package -DskipTests" >&2
  echo "Or set SCIENCELAB_CONSOLE_DIR to an existing agentspaces-groovy/console checkout." >&2
  exit 1
fi
case "${1:-}" in
  --check)
    runtime_classpath=$(cat "$console_dir/target/runtime-classpath.txt")
    export AGENTSPACES_PWS=off
    exec java --enable-native-access=ALL-UNNAMED -Djava.awt.headless=true \
      -cp "$console_dir/target/classes:$(dirname -- "$console_dir")/groovy/target/classes:$runtime_classpath" \
      groovy.ui.GroovyMain "$lab_dir/tools/verify.groovy" "$lab_dir"
    ;;
  --serve) exec "$console_dir/bin/agentspaces-groovy-console" --serve-project "$lab_dir/project.json" ;;
  '') exec "$console_dir/bin/agentspaces-groovy-console" "$lab_dir/project.json" ;;
  *) echo 'Usage: ./run.sh [--check | --serve]' >&2; exit 2 ;;
esac
