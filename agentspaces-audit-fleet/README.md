# AgentSpaces Flagship: Multi-Disciplinary Audit Fleet

A release is audited by a panel of security, licensing, and privacy specialists with no central reviewer: each raises findings in its own field, a signed quorum vote of the whole panel decides every finding, and a lead auditor rolls the confirmed ones into a risk verdict. It is the third of the four teaching fleets, written for Java developers who want to see a collective decision whose signed ballots are the record.

## Quick start: run the audit

You need JDK 21 and Maven. The AgentSpaces 0.7.0 libraries resolve from Maven Central. Nothing calls a model or needs a key.

```
./run-demo.sh      # the live demo: four findings, three specialists, one verdict (mvn -q compile exec:java)
mvn test           # five tests over real TCP, about five seconds
```

The demo binds ports 7681 to 7684, so stop one run before you start another. The tests pick free ports.

The demo confirms three of the four planted findings, dismisses `SEC-2`, and ends with the risk verdict `HIGH`, because a critical finding was confirmed. [The panel, made concrete](docs/the-panel.md) explains each vote.

## What it is

- Three specialists scan one content-addressed release bundle at once (`@SpaceNotify`) and raise findings.
- Every finding is a proposal in a vote space; each panelist casts one signed `@Ballot`, and the decision closes at a quorum of three.
- A `VOTE` grant names the three panelist peers, so any other peer's ballot counts for nothing.
- The lead (`@OnDecision`) records each verdict against the artifact's content hash. [What it shows](docs/what-it-shows.md) has the details.

## Add it to your build

The audit fleet builds on these AgentSpaces 0.7.0 artifacts from Maven Central, all with `groupId` `ai.badmonkey.agentspaces`:

```xml
<dependency>
  <groupId>ai.badmonkey.agentspaces</groupId>
  <artifactId>agentspaces-capabilities</artifactId>
  <version>0.7.0</version>
</dependency>
```

The full set is `agentspaces-api`, `agentspaces-common`, `agentspaces-identity`, `agentspaces-peering`, `agentspaces-discovery`, `agentspaces-space`, `agentspaces-agent`, and `agentspaces-capabilities` (the vote capability), plus `agentspaces-test-measure` for the tests. [About the audit fleet](docs/about.md) lists them, and the [pom.xml](pom.xml) has them all.

## Where to read next

1. **[The developer guide](https://www.badmonkey.ai/agentspaces/developer-guide.html)**: the vote capability, grants, and signed entries, chapter by chapter.
2. **[AgentSpaces](https://github.com/badmonkeyai/AgentSpaces)**: the libraries, the specification, and the other examples.
3. **[The intake fleet](../agentspaces-intake-fleet)**: the last teaching fleet, where signed extractions are the ballots and a filing traces back to a scan's content hash.
4. **[The documents](docs/README.md)**: everything this README leaves out, one topic per document, each with the reader it is written for.

## License

Copyright 2026 Bad Monkey, Inc. Licensed under the Apache License 2.0; see [LICENSE](LICENSE). AgentSpaces is an open project from Bad Monkey.
