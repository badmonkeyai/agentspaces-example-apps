# agentspaces-springai-jev-eg documents

The README is short by design: what this example is, how to run it, and what to add to a build. Everything else lives here, one topic per document.

| Document | What it holds |
|---|---|
| [About agentspaces-springai-jev-eg](about.md) | The support-desk scenario and the Spring blog post it comes from. |
| [Run the fleet](running.md) | Every run command, how each live key reaches only the peers that hold it, and what the fixtures do. |
| [What is in the fleet](fleet.md) | The nine peers, their keys and agents, the six spaces, and a diagram of one ticket's flow. |
| [Where Spring AI and TypeSafe come in](spring-ai-and-typesafe.md) | `FleetChatModel` and `ModelServer`, the take-lease advisor and its timeout rule, and the `JevJudge` questions. |
| [Key files](key-files.md) | Which file holds the records, each agent, the fixtures, the launcher, and the test. |
| [Key dependencies](dependencies.md) | The BOM, `agentspaces-springai`, the TypeSafe starter versions, and the pinned Spring and Jackson lines. |
| [Requirement to test map](requirements.md) | JV-01 to JV-10, each tied to what the one fleet test asserts. |
| [Numbers measured on the fixture path](measurements.md) | Start-up, one ticket end to end, model and System One request counts, and the whole scenario. |
| [Notes](notes.md) | The ordered log's fixed members, agent keys, lease versus model wait, single instances, and reduce reads. |
