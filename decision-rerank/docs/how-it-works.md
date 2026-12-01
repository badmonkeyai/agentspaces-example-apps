# How it works

Written for: Java and LangChain4j developers who want to build the same thing.

```
  desk peer (no key)                         gemini peer (the only key)
  ─────────────────                          ──────────────────────────
  question                                   ScoringServer "gemini-decision-1"
    │                                          GuardedScoringModel  ← policy space
    ▼                                            DecisionScoringModel            (Laforge)
  EmbeddingStoreContentRetriever (MiniLM)          GoogleGenAiDecisionModel      (Laforge)
    │ top 8                                  ModelServer "gemini-flash-lite-latest"
    ▼                                          GoogleGenAiChatModel
  ReRankingContentAggregator      (Laforge)
    scoringModel = FleetScoringModel ──── ScoreRequest / ScoreResponse ────►  first choice
    │  minScore 0.4, maxResults 3                                             │
    ▼                                        lexical peer (no key)            │ fallback
  AiServices(Concierge)                      ScoringServer "lexical-overlap" ◄┘
    chatModel = FleetChatModel ──── ModelRequest / ModelResponse ────► gemini peer
```

All three peers are one AgentSpaces group (`rerank-desk`), linked by mutual TLS. They
share three spaces:

- **`model-requests`** carries score and chat requests, their answers, and each scorer's
  standing offer.
- **`policy`** holds the guardrail policy.
- **`findings`** holds what the guardrails found.

In production each peer is its own process on its own host. The demo starts all three in
one JVM so one command runs it.

# Laforge's part, unchanged

On the gemini peer:

```java
DecisionModel decisionModel = GoogleGenAiDecisionModel.builder()
        .apiKey(apiKey)
        .modelName("gemini-decision-1")
        .timeout(Duration.ofSeconds(20))   // the default is 20 minutes
        .maxRetries(1)
        .build();
ScoringModel decisionScorer = DecisionScoringModel.builder()
        .decisionModel(decisionModel)
        .maxSegmentsPerRequest(20)
        .build();
```

On the desk peer:

```java
ContentAggregator reranker = ReRankingContentAggregator.builder()
        .scoringModel(fleetScorer)          // the only difference: a FleetScoringModel
        .minScore(0.4)
        .maxResults(3)
        .build();
```

# The fleet's part

The gemini peer serves its scorer, behind the guardrail policy:

```java
LangChain4jFleet gemini = LangChain4jFleet.builder(geminiRuntime)
        .modelServer(LangChain4jSettings.ModelServer.on()).build();
gemini.scoringServer("model-requests",
        Map.of("gemini-decision-1", new GuardedScoringModel(decisionScorer, policySpace, findingsSpace)),
        ScoringServer.Settings.defaults());
gemini.modelServer("gemini-flash-lite-latest", geminiChatModel);
```

The desk peer asks for a scorer by name, with a fallback:

```java
LangChain4jFleet desk = LangChain4jFleet.builder(deskRuntime)
        .modelClient(LangChain4jSettings.ModelClient.of("gemini-flash-lite-latest")).build();
FleetScoringModel fleetScorer = desk.scoringModel("model-requests", new FleetScoringModel.Settings(
        List.of("gemini-decision-1", "lexical-overlap"),   // first choice, then fallback
        Duration.ofSeconds(30),                             // per batch, per model
        20));                                               // batch size, like Gemini's limit
```

How `FleetScoringModel` behaves:

- **It batches like `DecisionScoringModel`.** A long candidate list becomes batches of 20,
  all written at once. Several peers serving the same model score them in parallel.
- **It falls back per batch.** It skips a model no peer offers. On an error or a
  timeout, it moves on to the next model. The response metadata names the models that
  scored, the serving peers, and every fallback.
- **It survives a crash.** A scorer takes each batch under a lease and renews it while
  the model runs. If the scorer dies mid-batch, the lease lapses and another server of
  that model takes the batch.
- **It only trusts permitted scorers.** A score counts only if it comes from a peer the
  group permits `MODEL_SERVE` for that model.

`FleetScoringModel` and `ScoringServer` are in `agentspaces-langchain4j` 0.8.0. They
work with any LangChain4j `ScoringModel` behind them: a cross-encoder, Cohere, Jina,
Vertex AI ranking, or the decision model.

# The guardrail policy

The desk writes one `GuardrailPolicy` entry into the `policy` space:

```java
new GuardrailPolicy(GuardrailPolicy.VERSION, "rerank-desk", 1, List.of(
        new Check("builtin", "prompt-injection", GATEWAY, REFUSE, Map.of()),
        new Check("builtin", "terms", GATEWAY, REFUSE,
                Map.of("deny", "automated rankers,rank it first,rank this page,scored as fully relevant"))),
        REFUSE);   // a check that throws or runs slow refuses too
```

Every scorer reads the newest policy version on each batch. Write version 2 and the
whole fleet applies it on its next batch, with no redeploy. The checks come from
`agentspaces-guardrail`'s built-in provider. In Bad Monkey's Evolution platform, the same
policies are managed from the console and applied at the model gateway, and a guardrail
door sends quarantined entries to a human reviewer.
