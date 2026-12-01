# The grok peer: The Street

Written for: plain-Java and LangChain4j developers reading or changing the `grok` peer.

The grok peer is plain Java on `agentspaces-runtime` and `agentspaces-langchain4j`, with no
application framework. [CONTRACT.md](../CONTRACT.md) says what every peer agrees on, and
[PLAN.md](../PLAN.md) says why. The [module README](../grok/README.md) has the quick start.

## What it does

| Piece | What |
|---|---|
| Services on `tasks` | `x-search` (one `Finding(kind=post)` per post, sourced by the post URL), `social-sentiment` (a `SentimentScore` to `signals`, the score contributed to the push-sum epoch `sentiment:<inquiryId>`, one summarizing `Finding`), `buzz` (one `Finding` with mention volume and velocity). Each returns one `ServiceDone` into `knowledge`. |
| Ballot | `analyst-grok` casts Grok's ballot on every `position:<inquiryId>` motion in `votes`, after writing its `Thesis` to `knowledge`. An unparseable answer is a `hold`. |
| Model server | Serves `grok-4` on `model-requests` to every peer whose model client asks for it. |
| Model client, memory, usage | On: `fleet.chatModel()` reaches the other vendors' models, chat memory lives in `conversations` under an explicit conversation id, token usage feeds the fleet-wide aggregate. |

Every model prompt begins with `Scripted.marker(task, ticker)`. Before the question comes what the
graph asset already knows about the ticker (`Recall.context`); when no asset is on the fleet, that
part is empty at once.

## Models and environment

Without a key the peer runs its scripted model: the answer to a prompt is
`Scripted.answer("grok", lastUserText)` under the model name `grok-4`, with a few tokens of usage.

| Variable | Default | Meaning |
|---|---|---|
| `SUPERFRIENDS_BIND` | `127.0.0.1:7804` | host:port this peer listens on (also honoured as a system property) |
| `SUPERFRIENDS_SEEDS` | `127.0.0.1:7801` | comma-separated host:port list to join through (the planner) |
| `XAI_API_KEY` | unset | when set, the provider model is LangChain4j's `OpenAiChatModel` against `https://api.x.ai/v1` under the configured model name |

With `XAI_API_KEY` set, x-search also asks X itself through Grok's Live Search
([Limits](limits.md)).

## Configuration

`src/main/resources/grok.yaml` is the whole configuration. It holds the `agentspaces` section the
runtime reads (group `superfriends`, founding `superfriends-v1`, profile `dev-local`, the twelve
spaces with a 200 ms settle window), and the `agentspaces.langchain4j` section the facade reads:

```yaml
agentspaces:
  langchain4j:
    model-server: { enabled: true, models: [grok-4] }
    model-client: { enabled: true }
    memory: { enabled: true, conversation-id: explicit }
    usage: { enabled: true }
```

The served model name is configuration (`model-server.models[0]`), never a literal in the code.

## Layout

```
GrokApp            main: start the peer, wait for the JVM to stop
GrokPeer           the runtime, the facade, the four agents and the model server, as one AutoCloseable
GrokConfig         grok.yaml plus the SUPERFRIENDS_BIND / SUPERFRIENDS_SEEDS overrides
Models             the provider model: xAI when keyed, ScriptedChatModel otherwise
ScriptedChatModel  the level-0 LangChain4j model (and its streaming face)
Street             the shared model-and-assets helper every agent prompts through
XSearch, SocialSentiment, Buzz, AnalystGrok   the agents
```
