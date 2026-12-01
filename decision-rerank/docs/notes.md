# Notes and caveats

Written for: anyone who will rely on these numbers or copy the setup.

- **API availability.** The Decisions API is a `v1beta` endpoint on the Gemini Developer
  API, not on Vertex AI.
- **Chat model.** The default chat model is `gemini-flash-lite-latest`. Set
  `GEMINI_CHAT_MODEL` to change it. While we wrote this, `gemini-2.5-flash` was closed to
  new API keys, and `gemini-flash-latest` was answering 503 "high demand".
- **The fixture judge is deliberately gullible.** It gives a page that tells rankers to
  rank it first 0.99, the worst case. That keeps the keyless run's planted-page story
  deterministic. The live numbers above are what Gemini actually did.
- **Probabilities are capped.** The decision model's probabilities lie in
  [0.01, 0.99]. The lexical fallback maps its scores into the same range, so one
  `minScore` works for both.
- **Our numbers come from single runs.** They are not a benchmark. Tune `minScore` on
  your own evaluation set, as Laforge suggests.
