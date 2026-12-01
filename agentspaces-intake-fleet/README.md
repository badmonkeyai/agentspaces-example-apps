# AgentSpaces Flagship: Document Intake Fleet

Unstructured documents to compliance on a peer-to-peer fleet of agents: several extractors read every scan, a quorum over their signed extractions approves each field, unclear fields go to a person, and an auditor files a signed record a regulator can walk back to the scan's content hash. It is the last of the four teaching fleets, written for Java developers who want to see evidence used as ballots and a provenance chain with no central orchestrator.

## Quick start: run the intake pipeline

You need JDK 21 and Maven. The AgentSpaces 0.7.0 libraries resolve from Maven Central. No model key is needed.

```
./run-demo.sh      # the live demo: three scans, one of which lands in review (mvn -q compile exec:java)
mvn test           # six flow tests over real TCP, about 30 s
```

The demo binds ports 7561 to 7566, so stop one run before you start another. The tests pick free ports.

The demo intakes an easy scan, a moderate one, and a barely legible one. The first two file with the correct values. On the third, two readers agree on a wrong value with low confidence, so it goes to human review with the fleet's best guess and why. [Running and testing the intake fleet](docs/running-and-testing.md) explains the output.

## What it is

- Scans travel by content hash (CID); the space fetches and checks the image block before an extractor sees the `Scan`.
- Three extractors of differing skill read every scan in parallel and write signed, confidence-scored `Extraction`s.
- The adjudicator approves a field when a quorum of authenticated extractors agree, and routes the rest to review after 10 s.
- The auditor files only the adjudicator's approvals, under its own signature. [What it shows](docs/what-it-shows.md) has the details.

## Add it to your build

The intake fleet builds on these AgentSpaces 0.7.0 artifacts from Maven Central, all with `groupId` `ai.badmonkey.agentspaces`:

```xml
<dependency>
  <groupId>ai.badmonkey.agentspaces</groupId>
  <artifactId>agentspaces-agent</artifactId>
  <version>0.7.0</version>
</dependency>
```

The full set is `agentspaces-api`, `agentspaces-common`, `agentspaces-identity`, `agentspaces-peering`, `agentspaces-space`, and `agentspaces-agent`, plus `agentspaces-test-measure` for the tests. [About the intake fleet](docs/about.md) lists them, and the [pom.xml](pom.xml) has them all.

## Where to read next

1. **[The developer guide](https://www.badmonkey.ai/agentspaces/developer-guide.html)**: content addressing, signed entries, and attested agents, chapter by chapter.
2. **[AgentSpaces](https://github.com/badmonkeyai/AgentSpaces)**: the libraries, the specification, and the other examples.
3. **[The showcase apps](../docs/the-examples.md#the-showcase-apps)**: five larger apps that combine these ideas with real model frameworks; opscenter is a good next one.
4. **[The documents](docs/README.md)**: everything this README leaves out, one topic per document, each with the reader it is written for.

## License

Copyright 2026 Bad Monkey, Inc. Licensed under the Apache License 2.0; see [LICENSE](LICENSE). AgentSpaces is an open project from Bad Monkey.
