# The gpt peer: The Analyst

Written for: Spring Boot and Spring AI developers reading or changing the `gpt` peer.

The `gpt` peer of the Superfriends fleet ([PLAN.md](../PLAN.md)), built to
[CONTRACT.md](../CONTRACT.md), is a Spring Boot 4.1 application on
`agentspaces-spring-boot-starter` and `agentspaces-springai`. It uses Spring AI's OpenAI model when
a key is set, and a scripted one when not. The [module README](../gpt/README.md) has the quick
start.

## What it brings to the hall

| Piece | Class | What it does |
|---|---|---|
| Model service | `GptConfig`, `ScriptedChatModel` | Serves `gpt-5` on the fleet's model wire (`agentspaces.springai.model-server`), calls the others' models (`model-client`), shares memory per inquiry (`memory`, explicit conversation id) and reports usage into `usage` |
| Services | `FilingsService`, `FundamentalsService`, `OptionsChainService` | One `@SpaceTake` each on `tasks`; findings and relations into `knowledge` with the hall tags; one `ServiceDone` per request |
| Report phase | `ChartService` | A `Chart` (SVG polyline of the fixture closes) into `reports` |
| Ballot | `AnalystGpt` | `analyst-gpt`: reads the inquiry's findings, asks the model for a thesis, writes the `Thesis`, votes |
| Asset | `VectorIndexer`, `HashingEmbeddingModel` | Every `Finding` and `Entity` in `knowledge` goes into a `SimpleVectorStore`, served as the `vectors` asset on `data` (`agentspaces.springai.vector-store`) |
| Desk | `DeskVolunteer`, `Desk`, `Executor` | Volunteer `desk-gpt` is a bean; after startup `Rendezvous.formDesk` waits for `desk-planner`, `desk-gpt`, `desk-claude`, registers the Raft coordinator over `orders`, then binds `executor-gpt` (`@OrderedTake`) through the facade |

The gpt peer also runs the filing room, which publishes the fixture filings to the content swarm
([Files in the swarm](files-in-the-swarm.md)).

### One note on the desk

The annotation binder requires the ordered coordinator's holder to be the space's registered
writer, and the Spring starter registers every space as `<peer>/app`. So `Desk` forms the desk
under `group.writer("orders")`'s local name (`app`) rather than the contract's literal
`executor-gpt`. The bound agent is still named `executor-gpt`, and its card says so. A plain-Java
peer that registers its spaces without a writer can pass `executor-<peer>` as written.

## Environment

| Variable | Default | Meaning |
|---|---|---|
| `SUPERFRIENDS_BIND` | `127.0.0.1:7802` | host:port to listen on |
| `SUPERFRIENDS_SEEDS` | `127.0.0.1:7801` | comma-separated seeds (the planner) |
| `OPENAI_API_KEY` | unset | set it and the peer builds `OpenAiChatModel` and `OpenAiEmbeddingModel` by hand; unset runs the scripted model and the hashing embedder |
| `SUPERFRIENDS_GPT_MODEL` | `gpt-5` | the served and requested model name (`superfriends.gpt.model`) |
| `SUPERFRIENDS_GPT_EMBEDDING_MODEL` | `text-embedding-3-small` | the OpenAI embedding model under a key |
| `SUPERFRIENDS_DESK_TIMEOUT` | `90s` | how long the desk waits for the other volunteers (`superfriends.desk.timeout`) |

The `SUPERFRIENDS_*` names are Spring placeholders, so a system property or a
`SpringApplicationBuilder.properties(...)` entry of the same name works as well as the environment.

## The test

`GptAppTest` starts a plain-Java observer (`FleetRuntime` from `agentspaces-runtime`) that founds
the group on a free port with the twelve spaces. Then it starts the Spring application in the same
JVM, seeded from it with `superfriends.desk.timeout=2s`. The test:

- writes `FilingsRequest`, `FundamentalsRequest`, `OptionsChainRequest` and `ChartRequest` to
  `tasks`, and reads the `ServiceDone`s, findings, relations and the `Chart` back;
- proposes `position:INQ-T1` through `VoteClient`, and reads the `Thesis` and the decision;
- queries the `vectors` asset through `DataQueryClient`;
- checks the `ModelServer` bean is running.

Every assertion reads a space.

A second test gives the observer a companion runtime, and binds stand-in volunteers named
`desk-planner` and `desk-claude` on the two plain-Java peers. Both form the same desk. It checks
that the gpt peer's desk forms, that `executor-gpt`'s card appears, and that a `TradeOrder`
written to `orders` is filled exactly once by `gpt`, at the fixture's last price, with a positive
log index.
