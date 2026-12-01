# Building

Written for: developers who build, test, or move one of the examples into a repository of its own.

Every app is on AgentSpaces `0.7.0`, which is on Maven Central (`agentspaces-clj` on Clojars).
That includes the Spring AI, LangChain4j and Micronaut bridges. So each app builds on its own
with no checkout of the core, which is the point: each is written to move to its own repository
as-is. The one exception for now is decision-rerank, which needs `agentspaces-langchain4j` 0.8.0:
install it locally until it is released.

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
