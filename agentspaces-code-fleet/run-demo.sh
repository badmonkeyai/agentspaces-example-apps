#!/bin/bash
# Copyright 2026 Bad Monkey, Inc. Licensed under the Apache License 2.0.
# The fleet engineering demo: nine issues across three areas, coding agents
# bidding by expertise and cost through AUCTION, review + CI feedback, and one
# worker dying mid-migration to show kill-tolerance.
set -e
cd "$(dirname "$0")"
mvn -q compile exec:java
