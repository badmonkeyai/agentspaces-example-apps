#!/bin/sh
# Builds the analyst UI: npm install, then a shadow-cljs release build into
# resources/public/js/main.js (committed, so run.sh needs no node at run time).
set -e
cd "$(dirname "$0")"
npm install
npx shadow-cljs release app
ls -la resources/public/js/main.js
