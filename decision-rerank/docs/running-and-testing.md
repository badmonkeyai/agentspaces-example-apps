# Running and testing

Written for: developers who run the demo, its tests, or the live FIT.

You need JDK 21 or later and Maven 3.9 or later.

`FleetScoringModel` ships in `agentspaces-langchain4j` 0.8.0. Until that release is on
Maven Central, install it locally first:

```bash
git clone https://github.com/badmonkeyai/agentspaces-langchain4j
(cd agentspaces-langchain4j && mvn -q install -DskipTests)
```

**No key.** A fixture decision model stands in for `gemini-decision-1`, and a fixture
chat model writes the answers:

```bash
mvn -q compile exec:java
```

**Live.** Get a Gemini API key at [aistudio.google.com](https://aistudio.google.com/apikey):

```bash
GEMINI_API_KEY=... mvn -q compile exec:java
```

**Without the policy.** See what the planted pages do:

```bash
GEMINI_API_KEY=... mvn -q compile exec:java -Dexec.args=--no-guardrail
```

**Tests.** `DecisionRerankFleetTest` runs the whole demo over TCP on the fixtures, with
and without the policy. `GeminiLiveFitTest` is one live run, opt-in:

```bash
mvn -q test
FIT_MODEL=real GEMINI_API_KEY=... mvn -q test -Dtest=GeminiLiveFitTest
```

The live demo takes about 45 seconds. The decision API is billed at $0.10 per million
input tokens and produces no output tokens ([Gemini API pricing](https://aistudio.google.com/docs/pricing),
"Gemini Decision 1", paid tier, read 2026-12-28).
