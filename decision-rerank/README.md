# decision-rerank

**RAG reranking with Gemini's decision model, run as a service on an AgentSpaces fleet.** Built on Guillaume Laforge's post [Reranking RAG results with Gemini Decision 1 and LangChain4j](https://glaforge.dev/posts/2026/11/30/reranking-rag-results-with-gemini-decision-1-and-langchain4j/) and the decision-model support he contributed to LangChain4j 1.24. His pipeline runs unchanged here. What changes is where the reranker runs: on one peer that holds the Gemini key, with a keyless fallback and the fleet's guardrails in front of it. For Java and LangChain4j developers. The full write-up is the [experiment report](https://badmonkeyai.github.io/agentspaces-example-apps/decision-rerank/).

## Quick start: rerank the handbook

You need JDK 21 or later and Maven 3.9 or later. `FleetScoringModel` ships in `agentspaces-langchain4j` 0.8.0. Until that release is on Maven Central, install it locally first:

```bash
git clone https://github.com/badmonkeyai/agentspaces-langchain4j
(cd agentspaces-langchain4j && mvn -q install -DskipTests)
```

Run the demo with no key. A fixture decision model stands in for `gemini-decision-1`:

```bash
cd decision-rerank
mvn -q compile exec:java
```

Run it live with a Gemini API key from [aistudio.google.com](https://aistudio.google.com/apikey). It takes about 45 seconds:

```bash
GEMINI_API_KEY=... mvn -q compile exec:java
```

Each question prints the embedding order, the reranked order and which model scored it, the guardrail findings, and the answer. Act 2 stops Gemini's scorer, and the lexical peer takes over. Add `-Dexec.args=--no-guardrail` to see what the planted pages do with no policy. The tests run with `mvn -q test`.

## What it is

- Three peers in one group: **gemini** (the only key; serves `gemini-decision-1` and the chat model), **lexical** (a keyless fallback scorer), and **desk** (retrieves, reranks and answers; no key).
- `FleetScoringModel`, a LangChain4j `ScoringModel` for Laforge's `ReRankingContentAggregator`, which reaches a scorer on another peer, in batches, with fallback.
- A guardrail policy in the fleet that refuses planted instructions before they are scored. The [results](docs/results.md) show what happened without it.

## Add it to your build

```xml
<dependency>
  <groupId>ai.badmonkey.agentspaces</groupId>
  <artifactId>agentspaces-langchain4j</artifactId>
  <version>0.8.0</version>
</dependency>
<dependency>
  <groupId>ai.badmonkey.agentspaces</groupId>
  <artifactId>agentspaces-guardrail</artifactId>
  <version>0.8.0</version>
</dependency>
<dependency>
  <groupId>dev.langchain4j</groupId>
  <artifactId>langchain4j-google-genai</artifactId>
  <version>1.24.1-beta34</version>
</dependency>
```

The example's [pom.xml](pom.xml) holds the full list (the LangChain4j BOM, the MiniLM embeddings, logging). [Running and testing](docs/running-and-testing.md) covers every run mode.

## Where to read next

- **The experiment report:** the [styled write-up](https://badmonkeyai.github.io/agentspaces-example-apps/decision-rerank/) of the same run, with charts.
- **Laforge's post:** [the original pipeline](https://glaforge.dev/posts/2026/11/30/reranking-rag-results-with-gemini-decision-1-and-langchain4j/) this example builds on.
- **The developer guide:** [the LangChain4j chapter](https://badmonkey.ai/agentspaces/developer-guide-langchain4j.html#langchain4j) covers fleet models, tools and the runtime.
- **agentspaces-langchain4j:** [the library](https://github.com/badmonkeyai/agentspaces-langchain4j) that provides `FleetScoringModel`.
- **The documents:** [docs/README.md](docs/README.md) indexes the results, how it works, running and testing, notes, and the file map.

## License

Apache License 2.0. See [LICENSE](LICENSE).
