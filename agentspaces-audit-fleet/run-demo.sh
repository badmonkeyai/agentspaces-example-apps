#!/bin/bash
# Copyright 2026 Bad Monkey, Inc. Licensed under the Apache License 2.0.
# The multi-disciplinary audit demo: a release with four planted problems,
# scanned by three discipline specialists, each finding adjudicated by a signed
# quorum vote of the panel, and rolled up into a risk verdict.
set -e
cd "$(dirname "$0")"
mvn -q compile exec:java
