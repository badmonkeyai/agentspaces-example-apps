# AgentSpaces Flagship: Fleet Engineering (Coding Swarm)

A repository's issues become task entries, coding agents bid for them by expertise and price, reviewers take the finished changes, and CI results flow back, all with no dispatcher and no queue broker. It is the second of the four teaching fleets, written for Java developers who finished the petclinic fleet and want to see allocation by auction and work that survives a dead worker.

## Quick start: run the coding swarm

You need JDK 21 and Maven. The AgentSpaces 0.7.0 libraries resolve from Maven Central. No API key and no model are involved.

```
./run-demo.sh      # the live demo (mvn -q compile exec:java): nine issues, one worker dying, all CI green
mvn test           # the swarm as a flow test over real TCP, about 9 seconds
```

The demo binds ports 7571 to 7576, so two demos at once collide. The test takes a free port per peer.

The demo kills the cheap "sweeper" coder partway through. Its closing lines name the issue the sweeper died on and the coder that finished it, then `9 of 9 issues allocated, with no central dispatcher`. A WARNING in the output is the sweeper's deliberate crash. [The economics, made concrete](docs/the-economics.md) walks through a recorded run.

## What it is

- An `issues` space on the `AUCTION` strategy: each coder prices each issue with its `@BidFunction`, and the lowest bid takes it with `@SpaceTake`.
- A `changes` space where any idle reviewer takes the next finished change and records a `CiResult`.
- Leased takes (5 s): a coder or reviewer that dies lets its lease lapse, and the work reappears for another.
- Six peers in one JVM over real TCP, each agent signing with a certified key of its own. [What it shows](docs/what-it-shows.md) has the details.

## Add it to your build

The swarm builds on these AgentSpaces 0.7.0 artifacts from Maven Central, all with `groupId` `ai.badmonkey.agentspaces`:

```xml
<dependency>
  <groupId>ai.badmonkey.agentspaces</groupId>
  <artifactId>agentspaces-agent</artifactId>
  <version>0.7.0</version>
</dependency>
```

The full set is `agentspaces-api`, `agentspaces-common`, `agentspaces-identity`, `agentspaces-peering`, `agentspaces-space`, and `agentspaces-agent`, plus `agentspaces-test-measure` for the tests. [About the code fleet](docs/about.md) lists them, and the [pom.xml](pom.xml) has them all.

## Where to read next

1. **[The developer guide](https://www.badmonkey.ai/agentspaces/developer-guide.html)**: conflict strategies, bid functions, and leased takes, chapter by chapter.
2. **[AgentSpaces](https://github.com/badmonkeyai/AgentSpaces)**: the libraries, the specification, and the other examples.
3. **[The audit fleet](../agentspaces-audit-fleet)**: the next teaching fleet, where a signed quorum vote decides each finding.
4. **[The documents](docs/README.md)**: everything this README leaves out, one topic per document, each with the reader it is written for.

## License

Copyright 2026 Bad Monkey, Inc. Licensed under the Apache License 2.0; see [LICENSE](LICENSE). AgentSpaces is an open project from Bad Monkey.
