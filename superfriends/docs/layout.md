# Layout

Written for: developers finding their way around the Superfriends source tree.

| Directory | What |
|---|---|
| [`PLAN.md`](../PLAN.md), [`CONTRACT.md`](../CONTRACT.md) | the design, and the build contract every peer follows |
| [`wire/`](../wire/README.md) | the hall's records and the `Hall` constants (no dependencies) |
| [`common/`](../common/README.md) | fixtures, the scripted model, tags, the desk rendezvous, the asset clients, the recall helpers, the swarm helpers (`Swarm`) and the filing documents |
| [`grok/`](../grok/README.md), [`gpt/`](../gpt/README.md), [`claude/`](../claude/README.md), [`planner/`](../planner/README.md), [`search/`](../search/README.md) | the Maven peers, each with its own README and level-0 test |
| [`graph/`](../graph/README.md) | the Clojure peer (deps.edn), `run.sh`, `clojure -M:test` |
| [`fleet-test/`](../fleet-test/README.md) | the six-JVM scenario test, and `Inquire`, the demo's inquirer |
| `run-demo.sh` | the demo script ([Running the demo](running.md)) |
| `two-host-audit.sh` | a traffic audit across two hosts, run in two containers ([fleet-test](../fleet-test/README.md)) |
| `out/` | the demo's output: logs, swarm pieces, each inquiry's file pack (not committed) |

The root `pom.xml` only lists the Maven modules and shares nothing. Each peer is a standalone
project with its own dependency management, because Spring pins Jackson 2 first and Micronaut
wants Jackson 3. The graph peer is a Clojure deps.edn project, not a Maven module.
