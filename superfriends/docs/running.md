# Running the demo and the tests

Written for: anyone who runs the Superfriends demo or its tests and wants every option.

## The demo script

```
./run-demo.sh                         # build, start planner/gpt/claude/grok/graph, run one ACME inquiry, stop
./run-demo.sh --watch                 # the same, then keep the fleet up; console at http://localhost:7890/
./run-demo.sh --join-search           # also start the late-joining web-search peer before the inquiry
./run-demo.sh --ticker NIMBUS --question "Is the CFO departure a reason to sell?"
./run-demo.sh --no-build              # skip the Maven build
XAI_API_KEY=... OPENAI_API_KEY=... ANTHROPIC_API_KEY=... ./run-demo.sh    # live models; any subset of keys
```

It needs JDK 25 (Micronaut 5.2 is Java 25 bytecode), Maven, and the Clojure CLI for the graph
peer. Without the Clojure CLI the graph is skipped, and the chair runs every service every time.

Without a key each vendor peer serves a scripted model that answers from fixtures, so the demo
runs offline and gives the same result every time.

## Ports

The peers listen on `127.0.0.1:7801` (the planner, which is the seed) to `7806` (the graph). The
console is on `7890` and the graph's analyst UI on `7893`. To move them:

| Variable | Default | What it moves |
|---|---|---|
| `SUPERFRIENDS_PORT_BASE` | `7800` | the peers listen on base+1 to base+6 |
| `SUPERFRIENDS_CONSOLE_PORT` | `7890` | the planner's console |
| `SUPERFRIENDS_GRAPH_HTTP_PORT` | `7893` | the graph peer's analyst UI |

## What you get

- The dossier is printed.
- The inquiry's file pack (`dossier.md`, `chart.svg`, `deck.md`) is fetched from the content
  swarm into `out/<inquiryId>/`, one line per file naming the peers that served it.
- Peer logs are under `out/logs/`, and each peer's swarm pieces under `out/content/<peer>/`. The
  script empties `out/content/` before each run, so old filings from an earlier run never reach the hall.

## The console

The console runs on the planner. It shows the swarm in its content panel (roots, holders,
fetches), takes the operator token `superfriends-operator`, and offers three commands:

- **open-inquiry**: opens an inquiry about a ticker.
- **ask-hall**: a graph or vector query with no model in the loop.
- **approve**: the human gate, used when `SUPERFRIENDS_OPERATOR=console`.

## The tests

- `mvn -q verify` at the project root runs each module's own level-0 tests (about a minute).
- The whole-fleet scenario, six JVMs driven by an observer, runs in a few minutes:

  ```
  mvn -q install -DskipTests && (cd fleet-test && mvn test -Dsuperfriends.fleet=true)
  ```

  It is `install`, not `package`, because the fleet test and the graph peer resolve
  `superfriends-wire` and `superfriends-common` from `~/.m2`. The scenario's peers listen on
  `7901` to `7906`; `-Dsuperfriends.port-base=8100` moves them when one is taken.
- The graph peer's tests: `cd graph && clojure -M:test`.

Every test runs the scripted models: the Maven builds keep the vendor keys out of every test JVM
and every peer a test starts.
