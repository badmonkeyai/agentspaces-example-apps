# Files

This document names the decision-rerank source files and what each one does in the fleet.

| File | What it is |
| --- | --- |
| `RerankFleet.java` | The three peers and the RAG pipeline |
| `RerankDemo.java` | Acts 1 and 2, printed |
| `GuardedScoringModel.java` | The guardrail policy applied to every chunk before scoring; findings to the fleet |
| `Policies.java` | The policy the desk writes |
| `LexicalScoringModel.java` | The keyless fallback scorer |
| `FixtureDecisionModel.java`, `FixtureChatModel.java` | Stand-ins when no key is set |
| `Corpus.java`, `resources/corpus/` | The Halcyon handbook |
| `resources/fixtures/judgments.properties` | The fixture decision model's answers |
