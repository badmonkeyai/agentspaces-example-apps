# The claude peer

Written for: Micronaut and LangChain4j developers reading or changing the `claude` peer.

The `claude` peer is Micronaut 5.2 on JDK 25, with the AgentSpaces Micronaut LangChain4j bridge
(`agentspaces-micronaut-langchain4j`), the MCP bridge (`agentspaces-micronaut-mcp`) beside it, and
Anthropic through `micronaut-langchain4j-anthropic`. [PLAN.md](../PLAN.md) calls it **The
Librarian**: long documents, entity graphs, the write-up. [CONTRACT.md](../CONTRACT.md) is the
spec this module follows. The [module README](../claude/README.md) has the quick start.

## What runs on this peer

| Piece | Class | Binding |
|---|---|---|
| `entity-lookup` | `EntityLookup` | `@SpaceTake` on `tasks` for `EntityLookupRequest`; writes one `Entity` per fixture person and the company, every fixture `Relation`, one `Finding(kind=entity)`; returns `ServiceDone` into `knowledge` |
| `document-digest` | `DocumentDigest` | `@SpaceTake` for `DocumentDigestRequest`; one `Finding(kind=digest)` per claim the model returns (`{"claims":[{claim, source}]}`); returns `ServiceDone` |
| `report` | `Report` | `@SpaceTake` for `ReportRequest`; the `Dossier` into `reports` (Decision first, then Summary from the model; Theses, Evidence with each text once, Position, Sentiment, Sources from the spaces; `findingIds` are knowledge entry ids from `readAllEntries`) |
| `deck` | `Deck` | `@SpaceTake` for `DeckRequest`; the `Deck` (Marp Markdown, six slides built from the dossier: Question, Decision and tally, the theses, Key evidence, Risks, Sources) into `reports` |
| `analyst-claude` | `Analyst` | `@Ballot(space = votes, prefix = "position:")`; parses `ticker=T;inquiry=ID;...`, asks the model for `{position, rationale, conviction}`, writes a `Thesis`, returns the position (`hold` when unparseable) |
| `desk-claude` | `Desk.Volunteer` | `@SpaceNotify` on `Fill` in `orders`; the card the other desks rendezvous on |
| `executor-claude` | `Desk.Executor` | `@OrderedTake` on `orders`, bound through `group.bind` by `Desk.Former` after `Rendezvous.formDesk` succeeds; `Fill` at `Fixtures.of(ticker).lastPrice()`, `filledBy = "claude"`, `logIndex` = the raft commit index once this peer's log applied the claim (`DeskLog`) |
| the model | `ScriptedModel` (+ `ScriptedStreamingModel`) | level 0: a LangChain4j `ChatModel` answering `Scripted.answer("claude", last user text)` as `claude-opus-4-6`; live: Anthropic's model from `micronaut-langchain4j-anthropic` |

Every service makes one model call. Its prompt starts with `Scripted.marker(task, ticker)` and
then `Recall.context(assets, ticker, question)` (the graph and vector assets, empty when absent).
So the model service, lease renewal and usage are exercised at level 0 too. Every hall write
carries `Tags.of(inquiryId, ticker, service)`; knowledge and reports leases are 30 days.

The services take their spaces from the Micronaut `FleetContext` (the `AgentSpaces` facade)
through the shared `Librarian` bean rather than `@SpaceRef` fields: one place to hold the model,
the asset client and the write conventions. `@SpaceRef` would inject too (the core binder wires it
on `spaces.bind`); it was simply not needed.

## Configuration

`src/main/resources/application.yml`:

```yaml
micronaut:
  server:
    port: ${SUPERFRIENDS_HTTP_PORT:-1}     # ClaudeApp starts the server only when the variable is set
agentspaces:
  bind: ${SUPERFRIENDS_BIND:127.0.0.1:7803}
  tick-millis: 250
  security: { profile: dev-local }
  groups:
    - name: superfriends
      founding: superfriends-v1
      seeds: ${SUPERFRIENDS_SEEDS:127.0.0.1:7801}
      spaces: [ model-requests, conversations, usage, inquiries, tasks, knowledge, signals,
                votes, orders, reports, data, mcp-calls ]   # each with settle-window-millis: 200
  micronaut:
    langchain4j:
      model-server: { enabled: true, models: [claude-opus-4-6] }
      model-client: { enabled: true }
      memory: { enabled: true, conversation-id: explicit }
      usage: { enabled: true }
    mcp:
      import: { enabled: false, space: mcp-calls }
      export: { enabled: false }
langchain4j:
  anthropic:
    enabled: ${SUPERFRIENDS_ANTHROPIC_ENABLED:false}
    api-key: ${ANTHROPIC_API_KEY:}
    chat-model: { model-name: claude-opus-4-6 }
superfriends:
  vendor: claude
  model: claude-opus-4-6
  scripted: ${SUPERFRIENDS_SCRIPTED:true}
  desk: { timeout: 90s }
```

Capabilities are the starter defaults: `aggregate`, `vote`, `semantic-discovery` on,
`ordered-log` off (the desk forms it in code). The votes space is `votes`.

`ClaudeApp.main` decides the model from the key:

- With `ANTHROPIC_API_KEY` set, it passes `langchain4j.anthropic.enabled=true` and
  `superfriends.scripted=false`.
- Without it, the opposite. The `ScriptedModel` bean
  (`@Requires(property = "superfriends.scripted", value = "true")`) is the peer's `ChatModel`, and
  the one the model server serves.

The model name is configuration (`superfriends.model`,
`agentspaces.micronaut.langchain4j.model-server.models`,
`langchain4j.anthropic.chat-model.model-name`), never a literal in code.

### Environment

| Variable | Default | Meaning |
|---|---|---|
| `SUPERFRIENDS_BIND` | `127.0.0.1:7803` | host:port this peer listens on |
| `SUPERFRIENDS_SEEDS` | `127.0.0.1:7801` | comma-separated seed list (the planner); `main` splits a list into `agentspaces.groups[0].seeds` |
| `SUPERFRIENDS_HTTP_PORT` | unset | when set, the Micronaut HTTP server starts on it (needed for the MCP export over HTTP); unset, no HTTP server at all |
| `ANTHROPIC_API_KEY` | unset | live model when set |
| `superfriends.desk.timeout` (property) | `90s` | how long to wait for the three desk volunteers before giving up on the executor |

`target/classpath.txt` is written by `maven-dependency-plugin:build-classpath` at `package`, so
the fleet test can spawn this peer as its own JVM. `mvn exec:java` runs the same main class.

## The test

`ClaudePeerTest` ([CONTRACT.md](../CONTRACT.md) section 10) runs the peer in-JVM at level 0 beside
an observer. The observer is a plain-Java `FleetRuntime` founded on a free port with the twelve
spaces, which the peer seeds from (`superfriends.scripted=true`,
`langchain4j.anthropic.enabled=false`, `superfriends.desk.timeout=2s`). The observer writes
requests and reads results:

1. `EntityLookupRequest("INQ-T1", "ACME")`: one `ServiceDone`, at least 4 `Entity` and 7
   `Relation` entries tagged `inquiry=INQ-T1`, one `Finding(kind=entity)`.
2. `DocumentDigestRequest`: three `Finding(kind=digest)` with filing URLs, `ServiceDone(findings = 3)`.
3. Two `Finding`s and a `Thesis` seeded by the observer, then `ReportRequest`: a `Dossier` whose
   Markdown carries both finding texts and the Theses, Decision, Position, Sentiment and Sources
   sections. `DeckRequest`: a `Deck` starting with `---`.
4. The observer proposes `position:INQ-T1` through `VoteClient` with the chair's question format.
   `analyst-claude` writes a `Thesis` with position `hold` (ACME: two risk factors, IV under 60
   percent) and its ballot is tallied. With no other desk in the test, the desk rendezvous times
   out and the peer continues without an executor.
5. The model server is running and serves exactly `claude-opus-4-6`; every service made its call.

## MCP, off by default

[PLAN.md](../PLAN.md) section 7.2 describes the MCP side. Both bridges are on the classpath
(`agentspaces-micronaut-mcp`, `micronaut-mcp-server-java-sdk`, `micronaut-mcp-client-langchain4j`)
and wired by configuration only. With the flags off they add nothing at startup. To turn them on:

**Import**: outside MCP servers become fleet agents `mcp-<name>`, called by any peer through
`McpToolCall` entries in `mcp-calls`.

```yaml
micronaut:
  mcp:
    client:
      transport: HTTP
      http:
        edgar: { url: https://edgar-mcp.example/mcp }
        wikidata: { url: https://wikidata-mcp.example/mcp }
agentspaces:
  micronaut:
    mcp:
      import: { enabled: true, space: mcp-calls, servers: [edgar, wikidata] }
```

**Export**: the hall's catalogue as MCP tools for Claude Code, Claude Desktop or any MCP client.
It needs the HTTP server, so set `SUPERFRIENDS_HTTP_PORT`.

```yaml
micronaut:
  mcp:
    server: { transport: HTTP, info: { name: superfriends, version: 0.2.0 } }
agentspaces:
  micronaut:
    mcp:
      export:
        enabled: true
        include-agents: [x-search, filings, entity-lookup, document-digest, report, deck, web-search]
```

Then `SUPERFRIENDS_HTTP_PORT=8093 java -cp ... ClaudeApp` serves the tools at
`http://127.0.0.1:8093/mcp`. The `agentspaces-micronaut` repository's `mcp/README.md` lists every
property.

## Notes

- Micronaut's `micronaut.server.port=-1` means "a random port", not "off". So `ClaudeApp` starts
  an `ApplicationContext` without the embedded server unless `SUPERFRIENDS_HTTP_PORT` is set,
  which is what the contract's "port -1 (off)" asks for.
- The YAML `seeds: ${SUPERFRIENDS_SEEDS:...}` binds one `host:port`. The properties binder accepts
  a single value as a list but does not split on commas, so `main` turns a comma-separated list
  into a list property itself.
- Keep agent beans free of Micronaut AOP annotations (`@Retryable`, `@Cacheable`, ...): the fleet
  binder reads the user class, and an intercepted subclass hides the annotations.
