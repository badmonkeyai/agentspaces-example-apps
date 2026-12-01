# AgentSpaces Flagship: PetClinic Fleet (Teaching Example)

**Start here.** A small veterinary clinic run by a nurse, two schedulers, and two vets that coordinate only through one shared AgentSpaces space: no orchestrator, no queue, no dispatcher. It is the first of the four teaching fleets, written for Java developers who want the clearest picture of what "coordinate through the space" means.

## Quick start: run the clinic

You need JDK 21 and Maven. The AgentSpaces 0.7.0 libraries resolve from Maven Central. No API key and no model are involved.

```
./run-demo.sh      # the live demo: four pets, six peers, no orchestrator (mvn -q compile exec:java)
mvn test           # the clinic as a flow test over real TCP
```

The demo binds ports 7781 to 7786, so stop one run before you start another. The test takes a free port for each peer.

The demo ends with the day's charts. The emergency and the urgent case go to the on-call vet at once, and the two routine visits are shared between the vets at 09:00 and 09:30. Which scheduler booked which pet can differ from run to run. [A representative run](docs/a-representative-run.md) explains the output.

## What it is

- A nurse (`@SpaceNotify`) triages each visit request, and each vet (`@SpaceNotify`) treats the appointments addressed to it.
- Two schedulers on two peers fold every triage into one slot book with `@SpaceReduce(mode = ORDERED)`, kept in step by a small ordered log.
- Six peers in one JVM over real TCP; the agents are plain objects bound through the `AgentSpaces` facade.
- The skeleton the other fleets build on: [What it shows](docs/what-it-shows.md) walks the whole flow.

## Add it to your build

The clinic builds on these AgentSpaces 0.7.0 artifacts from Maven Central, all with `groupId` `ai.badmonkey.agentspaces`:

```xml
<dependency>
  <groupId>ai.badmonkey.agentspaces</groupId>
  <artifactId>agentspaces-agent</artifactId>
  <version>0.7.0</version>
</dependency>
```

The full set is `agentspaces-api`, `agentspaces-common`, `agentspaces-identity`, `agentspaces-peering`, `agentspaces-discovery`, `agentspaces-space`, `agentspaces-agent`, and `agentspaces-capabilities` (the booking log), plus `agentspaces-test-measure` for the tests. [About the petclinic fleet](docs/about.md) lists them, and the [pom.xml](pom.xml) has them all.

## Where to read next

1. **[The developer guide](https://www.badmonkey.ai/agentspaces/developer-guide.html)**: the spaces, the annotations, and the binder this clinic uses, chapter by chapter.
2. **[AgentSpaces](https://github.com/badmonkeyai/AgentSpaces)**: the libraries, the specification, and the other examples.
3. **[The code fleet](../agentspaces-code-fleet)**: the next teaching fleet, which allocates work by auction and survives a worker's death.
4. **[The documents](docs/README.md)**: everything this README leaves out, one topic per document, each with the reader it is written for.

## License

Copyright 2026 Bad Monkey, Inc. Licensed under the Apache License 2.0; see [LICENSE](LICENSE). AgentSpaces is an open project from Bad Monkey.
