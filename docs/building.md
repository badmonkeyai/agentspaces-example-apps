# Building

Written for: developers who build, test, or move one of the examples into a repository of its own.

Each Maven app pins its AgentSpaces and framework versions in its own `pom.xml`.
The original teaching release uses AgentSpaces `0.7.0` from Maven Central; apps using
`0.8.0-SNAPSHOT` need the matching libraries installed locally until that version is released.
Consult each app's README for its current prerequisites. ScienceLab uses the existing
console runtime instead of a separate Maven build; see its section below.

Each teaching fleet needs JDK 21 and Maven. The showcase apps list their own prerequisites
in their READMEs. superfriends needs JDK 25 and the Clojure CLI. browser-council needs
Node 22 and the built `agentspaces-typescript` workspace beside this directory.

The AgentSpaces workspace gate builds and tests the four teaching fleets against
every core build, so they cannot drift from the code they demonstrate. The showcase
apps are not in the gate.

In any teaching fleet's directory:

```
mvn test                   # the fleet as a flow test over real TCP
mvn -q compile exec:java   # the live demo
```

Or run `./run-demo.sh` in an app directory.

## A note on the build

Every app's `pom.xml` pins its lifecycle plugin versions in a `pluginManagement`
block, so a build uses the same plugins whatever Maven version runs it.


## ScienceLab notebook project

ScienceLab uses the existing agentspaces-groovy-console 0.8.0-SNAPSHOT, with JDK 25 and its
bundled Clojure, DuckDB and chart runtimes. Build that sibling repository with
`mvn -B -ntp package -DskipTests`, then run `ScienceLab/run.sh` for the desktop tour or
`ScienceLab/run.sh --check` for four isolated notebook workers over TCP. This example has no
independent Maven build. Set `SCIENCELAB_CONSOLE_DIR` if the console checkout is elsewhere.
See [ScienceLab](../ScienceLab/README.md) for source regeneration and serving commands.
