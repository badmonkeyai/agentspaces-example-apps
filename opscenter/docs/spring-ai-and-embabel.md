# Where Spring AI and Embabel come in

Written for: Spring AI and Embabel developers who want to see where their framework meets the fleet.

**Spring AI.** The triage worker, the remediation planner and the three judges each hold a
`ChatClient` and ask for structured output (`.entity(Reading.class)` and so on). The
worker's client carries the `TakeLeaseAdvisor` from `agentspaces-springai`, which renews
the surrounding take lease on every model round trip. With `OPENAI_API_KEY` set the
client is `OpenAiChatModel`; without it, `ScriptedChatModel` answers from a script through
the same `ChatClient` path, format instructions and all.

**Embabel.** `src/embabel/java` compiles under `-Pembabel`. The planner knows two local
actions, report to incident and diagnosis to briefing, and cannot connect them. The bridge
generates an `@Agent` from the fleet's cards with one typed `@Action` per invocable card
action and deploys it on the `AgentPlatform` beside the local one. `Bridge.RESULT_SPACES`
says where each action's result appears (evidence for most, `actions` for the dispatcher's
order), so every generated action awaits its answer in the right space, and the planner
holds the `incidents`, `evidence` and `actions` spaces to do it. `AgentPlatform.createAgent` composes every
deployed action into one planning space, and GOAP plans `raise -> triage_Incident ->
brief`. The middle step is a leased round trip through the incidents space, which also
wakes the rest of the center, so the auth-gateway incident the planner raises is reviewed,
approved and executed like any other. Two things the application does on purpose: it
excludes the AgentSpaces auto-configurations, because it boards the fleet in code rather
than through the starter, and it waits for the triage card before bridging, because the
generated agent is a snapshot of the actions available at that moment.

```
mvn -Pembabel compile exec:java -Dopscenter.main=ai.badmonkey.agentspaces.opscenter.embabel.OpsCenterEmbabelApplication
```

Once every card has arrived, the generated agent has eleven actions, and Embabel's GOAP
planner logs an ERROR line for two of them, `watch_officer_RemediationDecision` and
`recorder_RemediationDecision`. Each generated action carries `@AchievesGoal`, and nothing in
the planning space produces the `RemediationDecision` those two consume, so the planner reports
them as unreachable goals. The plan to the briefing is unaffected.
