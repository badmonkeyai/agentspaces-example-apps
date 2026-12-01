# The planner peer: the chair

Written for: Spring Boot, Spring AI and Embabel developers reading or changing the `planner` peer.

The planner is the seed of the Superfriends fleet (`127.0.0.1:7801`) and the chair of its hall.
It is Spring Boot 4.1 on the AgentSpaces starter, `agentspaces-springai` (fleet model client, chat
memory in the `conversations` space, usage into `usage`) and the fleet console. It serves no model
and holds no key. [CONTRACT.md](../CONTRACT.md) sections 2, 7 and 9 say what it must do. The
[module README](../planner/README.md) has the quick start.

## What runs here

| Bean | Verb | Does |
|---|---|---|
| `Chair` | `@SpaceNotify(inquiries)` on `Inquiry` | lists gather services with a live card (`Cards.anyConsumer`), drops durable ones the graph says are fresh (`Recall.freshServices`; perishable ones are always asked), writes one request per service to `tasks` and an `EvidenceExpected` to `knowledge`; abandons the inquiry in `reports` when nothing is available |
| `EvidenceJoin` | `@SpaceJoin(knowledge, LEASED, settle 5s)` | `EvidenceExpected` + `ServiceDone` counted by it + optional `SentimentEstimate` -> `EvidenceJoined` in `inquiries` |
| `PositionProposer` | `@Propose(votes, position:, quorum 3)` on `EvidenceJoined` | the motion; question `ticker=T;inquiry=ID;findings=N;sentiment=V` |
| `SentimentWatch` | `@OnEstimate(sentiment:, 8 ticks)` | the settled push-sum average as a `SentimentEstimate` in `knowledge` |
| `DecisionDesk` | `@OnDecision(votes, position:)` | buy/sell: approval gate, then a `TradeOrder` into `orders`; hold: nothing; either way the report-phase requests (`chart`, `report`, `deck`) go to `tasks` |
| `PositionLedger` | `@SpaceReduce(orders, key ticker, name position)` | folds `Fill` into `PositionBook` (read it with `Reductions.current`) |
| `InquiryLedger` | `@SpaceNotify(reports)` on `Dossier` | `InquiryClosed(decided or held)` |
| `DeskVolunteer` | `@SpaceNotify(orders)` on `Fill` | the planner's desk card (`desk-planner`), logs fills |
| `DeskRunner` | `ApplicationRunner` | background thread: `Rendezvous.formDesk(...)` over the three desk volunteers, then `group.bind(new Executor(ordered))`; on timeout (`superfriends.desk.timeout`, 90s) it logs and runs without an executor |
| `Executor` | `@OrderedTake(orders)` | `TradeOrder` -> `Fill` (fixture last price, `filledBy planner`, Raft commit index); bound through the facade, not as a bean |

The planning rule sits behind one interface, `Planning` (`plan(inquiry, available, fresh)`), with
`RulePlanning` as the hand-written default (`@ConditionalOnMissingBean`). Under the Embabel profile
(below) a second main puts Embabel's GOAP planner in the chair's seat for the inquiry's spine. It
wraps the gather rule in `EmbabelPlanning`, which logs the platform's action set at every inquiry.
The chair and everything downstream do not change.

### The console

The console runs at `http://127.0.0.1:7890` and takes the token `superfriends-operator`.

- Commands: `open-inquiry` (ticker, question), `ask-hall` (query: coverage, timeline, neighbors,
  facts, contradictions, search; kind; name), `approve` (inquiryId).
- Panel `Hall`: inquiries with expected and done services, findings, theses, the decision and the
  closing outcome.

## Configuration

`application.yaml` follows the contract:

- bind `${SUPERFRIENDS_BIND:127.0.0.1:7801}`, seeds `${SUPERFRIENDS_SEEDS:}` (none by default; the
  planner is the seed);
- the twelve spaces at a 200 ms settle window, `dev-local`, tick 250 ms;
- the console on `${SUPERFRIENDS_CONSOLE_PORT:7890}` with commands enabled;
- `agentspaces.springai.model-client.enabled`, `memory.enabled` with `conversation-id: explicit`,
  `usage.enabled` with `metrics-space: usage`.

Planner-only settings:

| Property | Default | Meaning |
|---|---|---|
| `superfriends.operator` | `${SUPERFRIENDS_OPERATOR:simulated}` | `console` waits for a console `Approval` before placing an order |
| `superfriends.model` | `${SUPERFRIENDS_PLANNER_MODEL:gpt-4.1-mini}` | the OpenAI model when `OPENAI_API_KEY` is set; the name the scripted model reports otherwise |
| `superfriends.desk.timeout` | `90s` | how long to wait for the three desk volunteers |
| `superfriends.chair.card-wait` / `card-settle` | `5s` / `1s` | how long the chair waits for service cards, and for the card set to stop changing, before planning |
| `superfriends.chair.report-phase` | `true` | whether the decision desk writes the report-phase requests (`chart`, `report`, `deck`) to `tasks`; `EmbabelPlannerApp` defaults it to `false` and commissions the dossier as a planned step |

## Models

Spring AI's `ChatClientAutoConfiguration` wants exactly one non-fallback `ChatModel`. The fleet's
`FleetChatModel` (model-client on) is registered as a `@Fallback` bean, so `ChatClient.Builder`
resolves to this peer's own `ChatModel` bean:

- at level 0, the scripted `ScriptedChatModel` (`Scripted.answer("planner", lastUserMessage)`,
  model name from `superfriends.model`, a few tokens of usage);
- with a key, a hand-built `OpenAiChatModel`.

A caller that wants its calls routed through the fleet injects `FleetChatModel` explicitly. The
hand-written chair makes no model call.

## Embabel in the chair's seat

`-Pembabel` puts Embabel 1.5.2 (`embabel-agent-starter`) and the AgentSpaces bridge
(`embabel-agentspaces`) on the classpath, and compiles `src/embabel/java` and
`src/embabel/test/java`. Without the profile nothing Embabel is on the classpath and `PlannerApp`
is unchanged.

The profile adds a second main,
`ai.badmonkey.agentspaces.superfriends.planner.embabel.EmbabelPlannerApp`. It is the same peer
(same `application.yaml`, starter, console, chair, join, motion, decision desk, desk) plus:

- Embabel's platform (`@EnableAgents`);
- a `SpringAiLlmService` named `superfriends` over the planner's own `ChatModel` (scripted at
  level 0). `--embabel.models.default-llm=superfriends` is added to the arguments, since Embabel's
  own default outranks builder properties;
- the bridge.

```
mvn -q -ntp -Pembabel verify     # both tests: PlannerFlowTest and EmbabelPlannerFlowTest
mvn -q -ntp -Pembabel package    # target/classpath.txt now carries the Embabel jars
java -cp target/classes:$(cat target/classpath.txt) \
    ai.badmonkey.agentspaces.superfriends.planner.embabel.EmbabelPlannerApp \
    --question "Should we hold into earnings?" --ticker ACME
```

`target/classpath.txt` is written by the dependency plugin at `package`. Only a `-Pembabel`
package includes the profile's jars, and a plain `mvn package` afterwards drops them again. The
fleet test and `run-demo.sh` start `PlannerApp` from that file either way:

- `PlannerApp` excludes Embabel's platform auto-configuration and the bridge by name
  (`@SpringBootApplication(excludeName = ...)`);
- its component scan skips the `embabel` subpackage.

So the plain planner boots the same with or without the Embabel jars present (checked: both mains
start from the `-Pembabel` classpath). Without `--question` the seat boots, deploys the fleet
agent and waits; the console and the hand-written chair work as before.

### What GOAP plans

The local `@Agent` `HallPlanner` knows four typed actions and cannot write a dossier:

| Action | In -> out | Does |
|---|---|---|
| `open` | `Question -> Inquiry` | recall first (`Recall.freshServices` and `Assets.coverage`, logged), then writes the `Inquiry` into `inquiries` with the hall's tags, which wakes the hand-written chair and the whole hall |
| `awaitDecision` | `Inquiry -> Decided` | polls `VoteClient.decision(position:<inquiryId>)` up to `superfriends.embabel.decision-timeout` (5m); a local wait, nothing leased |
| `commission` | `Decided -> ReportRequest` | the dossier request |
| `brief` (`@AchievesGoal`) | `Dossier -> Verdict` | the position from the decision and a one-paragraph summary the model writes under `Scripted.marker("summarize", ticker)` (the scripted model answers from the fixture) |

The bridge (`HallBridge`) builds `RemoteActions.over(group, peerId)` with the hall's routes:
every request type into `tasks`, `ServiceDone` awaited in `knowledge`, and `Dossier`/`Chart`/`Deck`
in `reports` (`RemoteActions` alone would await a result in the take space). The starter's
auto-deployer deploys it as the generated agent `remoteFleet`, with one action per live foreign
card (`x_search_XSearchRequest`, `report_ReportRequest`, ...), redeploying as cards arrive.

There is one planning space over both agents (`platform.createAgent`), and GOAP finds this plan,
as the log records it (`PlanLog`, class names shortened):

```
GOAP plan for <process> (goal HallPlanner.brief):
  HallPlanner.open -> HallPlanner.awaitDecision -> HallPlanner.commission
  -> RemoteFleetAgent$<id>.report_ReportRequest -> HallPlanner.brief
process <process> ran: open -> awaitDecision -> commission -> report_ReportRequest -> brief
```

- Embabel re-plans after every action, so the log shows the plan shrinking by one step each time.
  The first line is the plan made before anything ran.
- `report_ReportRequest` is a leased round trip. The `ReportRequest` is written to `tasks`,
  Claude's report service takes it and completes the `Dossier` into `reports`, and the planner's
  call returns with it (`superfriends.embabel.action-timeout`, 2m).
- `EmbabelPlanning` logs the actions the platform knows at every inquiry. So a reader can watch
  the planner's action set grow when the search peer joins: its `web_search_WebSearchRequest`
  appears on the next inquiry without a restart.

### The Embabel test

`EmbabelPlannerFlowTest` (under the profile only) boots the seat on free ports beside three
observer `FleetRuntime`s, with two fake gather services, three buying analysts and a fake `report`
service. It waits for the report action to be deployed, runs a `Question("ACME", ...)`, and
asserts:

- the `Verdict` is `buy`;
- the plan has the fleet action between `commission` and `brief`;
- the chair's `EvidenceExpected`, the join, the decision, the approval and the order are in the
  spaces;
- exactly one `Dossier` exists, and no chart or deck request was written.

### Limits

- *Stale actions until restart.* The platform exposes no undeploy, so an action whose card lapsed
  stays in the previously deployed generation until the process restarts. A plan over it times
  out at the action timeout and fails. New actions do arrive live (the deployer redeploys on
  every change of the action set).
- *The report-phase toggle.* The seat runs with `superfriends.chair.report-phase=false`, so the
  decision desk writes no `chart`, `report` or `deck` request. The plan commissions the dossier,
  and nothing commissions the chart or the deck. Set it `true`
  (`--superfriends.chair.report-phase=true`) to get all three from the desk as well, at the cost of
  a second dossier.
- The plan is the inquiry's spine. Which gather services to ask is still the chair's recall rule
  (`EmbabelPlanning` delegates to `RulePlanning`); the plan does not fan out over the street
  services.
- A fleet action's request entry is written by `RemoteActions` without the hall's tags. The
  services take by type, so nothing breaks, but the console shows that entry without its inquiry
  tag.
- `--question` plans on the startup thread, one question per run. The console's `open-inquiry`
  still works beside it, but goes through the hand-written chair, not through GOAP.
