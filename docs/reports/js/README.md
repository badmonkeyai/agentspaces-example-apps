# Scripts

The scripts the report pages load for code colouring, charts and animation.

- [`highlight.js`](highlight.js): colours `<code data-lang="java|bash|yaml|text">` blocks. No dependencies.
- [`charts.js`](charts.js): renders `[data-chart]` elements from inline JSON, either rerank score panels or grouped bars (`"kind": "grouped"`), with hover and focus tooltips.
- [`bm-anim.js`](bm-anim.js): the Bad Monkey animation engine (`BMA.register`, `BMA.mount`), copied unchanged from the
  new company site draft (`web/site-drafts/new-company-site/assets/js/bm-anim.js`).
- [`agent-kit.js`](agent-kit.js): mounts every `<figure class="scene" data-scene="ID">` when it scrolls into view, with
  a Pause/Play button and a text version; copied unchanged from `web/site-drafts/agent-kit.js`.
- [`interop-scenes.js`](interop-scenes.js): the `interop-peers` scene, kept for pages that animate a fleet, adapted from the company
  site's "Agents as peers" scene (`ak2-peers` in `web/site-drafts/agent-scenes2.js`).
