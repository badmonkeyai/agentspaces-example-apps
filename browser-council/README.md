# The Senate Committee on Keeping It Real (browser council)

A committee of senators votes on a slate of silly motions over one AgentSpaces fleet that spans two Java peers, a public web page, a resident browser tab, a Node process, and a Durable Object on workerd. It is for developers who want to see Java and JavaScript peers, browsers included, share spaces, votes, and an exactly-once ordered log. It runs with no API keys.

## Quick start: run the committee

You need JDK 21 or newer, Maven, Node 22 or newer, and the `agentspaces-typescript` workspace checked out two directories up and built (`npm run build` and `npm run build:packages`, with esbuild, Playwright's Chromium, and workerd in its `node_modules`). No API key: the personas answer through a fixture model.

```
mvn -q compile exec:java                      # the demo: gallery at http://127.0.0.1:8787/, Ctrl-C to adjourn
mvn -q test -Dcouncil.required=true           # the whole session headless, on free ports
```

The demo builds the pages, starts both Java peers, the Node clerk, the Archive on workerd, and a headless Citizen, then tables the ten motions one by one. It uses ports 7711 to 7714, 7721, and 8787. [Run the council](docs/running.md) covers the browser pages to open, live Claude Haiku, and the Compose recipe.

## What it is

- Thirteen seats, eleven of them counted voters (the Speaker chairs and The Fence abstains): scripted senators and the Speaker on one Java peer, LLM personas on another, and a Citizen who votes from a browser tab.
- A static page joins over `wss` with one import and one call (`joinCouncil`) and renders the live scoreboard.
- Every decision is minuted once through an ordered log with a Node voter, whose leader is killed mid-session.
- A workerd Durable Object records each minute once under a forced retry; two pages pass whip notes over WebRTC.

## Add it to your build

The Java peers import the AgentSpaces BOM from Maven Central and pin `agentspaces-springai`; the JavaScript side uses the `@agentspaces/*` packages of the TypeScript client:

```xml
<dependency>
  <groupId>ai.badmonkey.agentspaces</groupId>
  <artifactId>agentspaces-dependencies</artifactId>
  <version>0.8.0</version>
  <type>pom</type>
  <scope>import</scope>
</dependency>
<!-- in <dependencies>: agentspaces-spring-boot-starter, -capabilities, -transport-http, -connect-core (versions from the BOM) -->
<dependency>
  <groupId>ai.badmonkey.agentspaces</groupId>
  <artifactId>agentspaces-springai</artifactId>
  <version>0.8.0</version>
</dependency>
```

Spring Boot 4.1.1, Spring AI 2.1.0-RC2, and Netty 4.1 on the Java side; `@agentspaces/client`, `browser`, `webrtc`, `workers`, `connect`, `node`, and `ordered` on the JavaScript side (`package.json`). [The composition](docs/composition.md) says which piece uses which.

## Where to read next

1. **[The developer guide](https://badmonkey.ai/agentspaces/developer-guide.html)**: spaces, votes, ordered takes, and the transports the browsers dial.
2. **[AgentSpaces](https://github.com/badmonkeyai/AgentSpaces)**: the core libraries, the protocol, and example 18, whose claims flow became this vote.
3. **[agentspaces-typescript](https://github.com/badmonkeyai/agentspaces-typescript)**: the client and the browser, WebRTC, Workers, Node, and ordered-log packages the JavaScript peers use.
4. **[agentspaces-springai](https://github.com/badmonkeyai/agentspaces-springai)**: `ModelServer` and `FleetChatModel`, which let one peer serve the model to every senator.
5. **[The documents](docs/README.md)**: the cast, the composition, ports, the test map, what was run, and the gaps found.

## License

Apache License 2.0, Copyright 2026 Bad Monkey, Inc. See [LICENSE](LICENSE).
