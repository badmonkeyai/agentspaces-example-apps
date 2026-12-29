# superfriends-grok: The Street

**The grok peer of the Superfriends example**, for plain-Java developers who want to see an AgentSpaces peer with LangChain4j and no application framework. It reads the street for the hall: posts on X, social sentiment and buzz. It serves xAI's `grok-4` to the whole fleet, and casts Grok's ballot on every position vote. Without `XAI_API_KEY` it runs a scripted model on fixtures.

## Quick start: build, test and run the grok peer

You need JDK 21 or newer and Maven. The peer reads the shared `superfriends-wire` and `superfriends-common` modules from `~/.m2`, so install them once from the project root:

```
cd ..                                       # the superfriends directory
mvn -q -ntp install -DskipTests -pl wire,common
cd grok
```

Then test, package and run the peer:

```
mvn -q -ntp verify            # builds, runs the level-0 test beside an observer peer
mvn -q -ntp package           # also writes target/classpath.txt
java -cp target/classes:$(cat target/classpath.txt) ai.badmonkey.agentspaces.superfriends.grok.GrokApp
```

The test needs no key and no network: an observer peer founds the fleet on a free port, the grok peer joins it, and every assertion reads a space. Run on its own, the peer listens on `127.0.0.1:7804` and seeds from the planner on `127.0.0.1:7801` (`SUPERFRIENDS_BIND`, `SUPERFRIENDS_SEEDS`). To see it work with the others, run `../run-demo.sh`.

## What it is

- Three services on `tasks`: `x-search`, `social-sentiment` (which also feeds a push-sum epoch) and `buzz`.
- `analyst-grok`: writes a `Thesis` and casts Grok's ballot on each `position:<inquiryId>` motion.
- A model server for `grok-4`, a model client, chat memory and token usage, all over the fleet's model wire.
- One YAML file (`grok.yaml`) is the whole configuration; `FleetRuntime` builds the peer from it.

## Add it to your build

The module is `ai.badmonkey.agentspaces.examples:superfriends-grok:0.8.0`, installed into your local Maven repository by `mvn install` in `superfriends/`. It builds on:

- `ai.badmonkey.agentspaces:agentspaces-runtime` and `agentspaces-langchain4j` 0.8.0, versions from the `agentspaces-dependencies` BOM;
- `dev.langchain4j:langchain4j-open-ai` (LangChain4j 1.20.0 BOM), which also reaches xAI's OpenAI-compatible endpoint;
- `com.fasterxml.jackson.dataformat:jackson-dataformat-yaml` (Jackson 2.21.7 BOM), for the configuration;
- `superfriends-wire` and `superfriends-common` 0.8.0.

## Where to read next

1. **[The grok peer in depth](../docs/grok-peer.md)**: every piece, the environment, the configuration and the classes.
2. **[Superfriends](../README.md)**: the whole fleet and the demo.
3. **[The documents](../docs/README.md)**: the flow of one inquiry, the cast, and the limits.
4. **The peers it talks to**: the [planner](../planner/README.md) (the seed and the chair), [gpt](../gpt/README.md) and [claude](../claude/README.md) (the other analysts and models), and the [graph](../graph/README.md) asset it recalls from.

## License

Apache License 2.0, Copyright 2026 Bad Monkey, Inc. See [LICENSE](../LICENSE) and [NOTICE](../../NOTICE).
