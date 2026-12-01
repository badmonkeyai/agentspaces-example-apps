# About the AgentSpaces example apps

Written for: developers who want to know what this collection is before they pick an example.

Nine standalone example applications, each a complete fleet of coordinating agents
built on the shipped AgentSpaces libraries — no orchestrator, no broker, no central
queue. Each one is a self-contained Maven project with its own `pom.xml`, a live
demo, and a flow test over real TCP, so any of them can be lifted into its own
repository as-is.

They come in two groups. The four **teaching fleets** each add one coordination
idea to the one before. The five **showcase apps** combine many of those ideas with
real model frameworks (Spring AI, LangChain4j, Micronaut, Embabel, TypeSafe Jev) and
runtimes beyond the JVM (browsers, Node, workerd, Clojure).

[The examples](the-examples.md) describes each one, and [Building](building.md) says
what each needs to build and run.
