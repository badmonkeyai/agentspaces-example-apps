# About decision-rerank

Written for: anyone deciding whether this example is worth their time.

This example is built on Guillaume Laforge's post
[**Reranking RAG results with Gemini Decision 1 and LangChain4j**](https://glaforge.dev/posts/2026/11/30/reranking-rag-results-with-gemini-decision-1-and-langchain4j/)
(30 November 2026), and on the decision-model support he contributed to LangChain4j 1.24.
His earlier post,
[Reviving My AI Sci-Fi Story Agent](https://glaforge.dev/posts/2026/11/23/reviving-my-sci-fi-story-agent-with-consistent-characters-and-narrative/),
used the same model to replace LLM-as-a-Judge steps.

His idea: a RAG pipeline usually reranks its retrieved chunks with a cross-encoder.
Gemini's decision model (`gemini-decision-1`) can do the job instead. It answers "does
this chunk help answer the query?" for up to 20 chunks in one pass, returns a calibrated
probability for each, and produces no output tokens.

His LangChain4j pipeline runs unchanged here. What this example changes is **where the
reranker runs**:

- **The reranker is a fleet service.** One peer holds the Gemini key and serves
  `gemini-decision-1`. The peer that answers questions holds no key. It reaches the
  reranker through `FleetScoringModel`, an ordinary LangChain4j `ScoringModel`.
- **Fallback is built in.** When Gemini's scorer leaves the fleet, the next scorer in
  the list takes over, here a keyless lexical one. The desk keeps answering, at a cost
  the demo shows.
- **Guardrails screen every chunk before it is scored.** Laforge warns that a document
  can try to inflate its own score. A guardrail policy in the fleet stops planted
  instructions before they reach Gemini. We measured what happens without it: see [Results](results.md).

The [experiment report](https://badmonkeyai.github.io/agentspaces-example-apps/decision-rerank/)
covers the same run as a styled page: an executive summary, the results with charts, how
it works, how we tested it, and where Bad Monkey Evolution takes the guardrails further.
Its source is [`docs/reports/decision-rerank/`](../../docs/reports/decision-rerank/index.html).

## Thanks

To Guillaume Laforge, for the post, the LangChain4j decision-model integration, and
`DecisionScoringModel`, which this example uses as-is.
