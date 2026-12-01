#!/bin/bash
# Copyright 2026 Bad Monkey, Inc. Licensed under the Apache License 2.0.
# The teaching demo: a veterinary clinic that runs itself by choreography.
# Four pets flow from request to finished chart through a nurse, two schedulers,
# and two vets that each only watch the space and react.
set -e
cd "$(dirname "$0")"
mvn -q compile exec:java
