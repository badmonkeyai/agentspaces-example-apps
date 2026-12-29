# AgentSpaces Example Apps

Twelve example projects for AgentSpaces, Bad Monkey AI's open-source peer-to-peer coordination framework for AI agents and services: four teaching fleets, seven framework showcase apps, and **ScienceLab**, a four-notebook Groovy/Clojure data science tour. They demonstrate coordinating agents on AgentSpaces without a central work queue. The Java fleets are self-contained Maven projects; ScienceLab runs in agentspaces-groovy-console.

## Quick start: run the first teaching fleet

The petclinic fleet is the place to start. You need JDK 21 and Maven; the AgentSpaces 0.8.0 libraries resolve from Maven Central, and no API key or model is involved.

```
cd agentspaces-petclinic-fleet
./run-demo.sh      # the live demo: four pets, six peers, no orchestrator
mvn test           # the clinic as a flow test over real TCP
```

A nurse, two schedulers, and two vets coordinate only through one shared space, and the demo ends with the day's charts. The demo binds ports 7781 to 7786. [The petclinic fleet's README](agentspaces-petclinic-fleet/README.md) explains what you see.

## What it is

- Four **teaching fleets**, read in order, each adding one idea: petclinic (choreography), code (auctions), audit (signed quorum votes), intake (evidence as ballots).
- Seven **showcase apps** on real model frameworks and runtimes: opscenter, agentspaces-springai-jev-eg, superfriends, browser-council, decision-rerank, interop-desk, and model-desk.
- **[ScienceLab](ScienceLab/)** adds two Groovy and two Clojure notebooks: synthetic data, quality checks, model evaluation, remote inference and a published report.
- All twelve run on a laptop with no API keys. ScienceLab fits its own numerical model; the framework showcases offer scripted or fixture-model paths.
- [The examples](docs/the-examples.md) describes each one; [experiment reports](https://badmonkeyai.github.io/agentspaces-example-apps/) are published from [`docs/reports/`](docs/reports).

## Try the notebook data science tour

With the current agentspaces-groovy-console built in the sibling checkout:

```sh
cd ScienceLab
./run.sh          # open all four notebook tabs
./run.sh --check  # execute their real TCP flow in four worker JVMs
```

See [ScienceLab](ScienceLab/README.md) for console prerequisites, run order and the notebook-feature tour.

## Add it to your build

The original Java teaching examples build on AgentSpaces 0.8.0 from Maven Central, `groupId` `ai.badmonkey.agentspaces`. The teaching fleets need only the core libraries:

```xml
<dependency>
  <groupId>ai.badmonkey.agentspaces</groupId>
  <artifactId>agentspaces-agent</artifactId>
  <version>0.8.0</version>
</dependency>
```

The showcase apps add a framework bridge such as `agentspaces-springai`, `agentspaces-langchain4j`, or `agentspaces-micronaut`. Each app's `pom.xml` names its own set, and [Building](docs/building.md) lists the versions and prerequisites per app.

## Where to read next

1. **[The example apps guide](https://badmonkey.ai/agentspaces/examples/index.html)**: a page for each example, what it shows, and how to run it.
2. **[The developer guide](https://badmonkey.ai/agentspaces/developer-guide.html)**: the spaces, the annotations, and the framework bridges these examples use, chapter by chapter.
3. **[AgentSpaces](https://github.com/badmonkeyai/AgentSpaces)**: the libraries, the specification, and the language clients.
4. **[The petclinic fleet](agentspaces-petclinic-fleet)**: the first teaching fleet, then code, audit, and intake in that order.
5. **[The AgentSpaces packages map](https://badmonkey.ai/agentspaces/packages.html)**: every open package on one page, by layer and language, with its guides and repository.
6. **[The documents](docs/README.md)**: everything this README leaves out, one topic per document.

## License

Copyright 2026 Bad Monkey, Inc. Licensed under the Apache License 2.0; see [LICENSE](LICENSE) and [NOTICE](NOTICE). AgentSpaces is an open project from Bad Monkey.
