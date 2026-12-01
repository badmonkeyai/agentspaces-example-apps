#!/bin/bash
# Copyright 2026 Bad Monkey, Inc. Licensed under the Apache License 2.0.
# The document intake fleet demo: three scans through extraction, quorum
# adjudication, human-review routing, and signed compliance filing.
set -e
cd "$(dirname "$0")"
mvn -q compile exec:java
