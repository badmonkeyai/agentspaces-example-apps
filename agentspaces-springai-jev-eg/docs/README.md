# agentspaces-springai-jev-eg documents

Written for: anyone who read the README and wants the rest of the story.

The README is short by design: what this example is, how to run it, and what to add to a build. Everything else lives here, one topic per document.

| Document | Written for | What it holds |
|---|---|---|
| [About agentspaces-springai-jev-eg](about.md) | anyone new to this example | The support-desk scenario and the Spring blog post it comes from. |
| [Run the fleet](running.md) | developers who run the demo or the test | Every run command, how each live key reaches only the peers that hold it, and what the fixtures do. |
| [What is in the fleet](fleet.md) | developers who want to know which peer does what | The nine peers, their keys and agents, the six spaces, and a diagram of one ticket's flow. |
| [Where Spring AI and TypeSafe come in](spring-ai-and-typesafe.md) | Spring AI developers | `FleetChatModel` and `ModelServer`, the take-lease advisor and its timeout rule, and the `JevJudge` questions. |
| [Key files](key-files.md) | developers reading the source | Which file holds the records, each agent, the fixtures, the launcher, and the test. |
| [Key dependencies](dependencies.md) | developers who copy this build | The BOM, `agentspaces-springai`, the TypeSafe starter versions, and the pinned Spring and Jackson lines. |
| [Requirement to test map](requirements.md) | reviewers | JV-01 to JV-10, each tied to what the one fleet test asserts. |
| [Numbers measured on the fixture path](measurements.md) | developers who want timings and counts | Start-up, one ticket end to end, model and System One request counts, and the whole scenario. |
| [Notes](notes.md) | developers adapting this example to a deployment | The ordered log's fixed members, agent keys, lease versus model wait, single instances, and reduce reads. |
