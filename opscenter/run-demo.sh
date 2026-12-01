#!/usr/bin/env bash
# Runs the operations center. With no OPENAI_API_KEY the agents use scripted models
# through the same Spring AI ChatClient path; with one, they call OpenAI.
# Pass --watch to keep the fleet and the console (http://localhost:7820/) up afterwards.
# The peers use 7800-7811; OPSCENTER_BASE_PORT and OPSCENTER_CONSOLE_PORT move them.
set -euo pipefail
cd "$(dirname "$0")"
if [[ -z "${OPENAI_API_KEY:-}" ]]; then
  echo "no OPENAI_API_KEY in the environment: the agents answer from the scripted models"
fi
# `compile` first: this project sits outside the reactor, so nothing else builds its classes.
mvn -q compile exec:java -Dexec.cleanupDaemonThreads=false -Dstdout.encoding=UTF-8 -Dexec.args="$*"
