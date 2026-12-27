# About the AgentSpaces example apps

Written for: developers who want to know what this collection is before they pick an example.

AgentSpaces is a P2P framework to quickly discover and join P2P networks, where agents, software services, and people share assets, queries, results, and coordinate. The framework helps you build fleets of agents, tie in other software, and coordinate across them with a replicated tuple space, quorum building, and more. Agents post work, claim tasks, publish results, vote on decisions, and recover from each other's failures. There is no broker, no registry, no scheduler, and no server to keep alive. Coordination is peer-to-peer, secured end to end, and replicated across the fleet. AgentSpaces Example Apps provides ten example projects: four teaching fleets, five framework showcases, and the ScienceLab notebook tour.

Ten example projects demonstrate coordinating agents on AgentSpaces. The nine fleet applications
are self-contained Maven projects; ScienceLab is a Groovy/Clojure notebook project running on the
existing agentspaces-groovy-console runtime. Each has a runnable demonstration and a real-TCP check.

The fleet applications come in two groups. The four **teaching fleets** each add one coordination
idea to the one before. The five **showcase apps** combine many of those ideas with
real model frameworks (Spring AI, LangChain4j, Micronaut, Embabel, TypeSafe Jev) and
runtimes beyond the JVM (browsers, Node, workerd, Clojure).

ScienceLab adds a four-notebook data science tour with two Groovy and two Clojure peers,
from seeded readings to a discoverable model and a published HTML report.

[The examples](the-examples.md) describes each one, and [Building](building.md) says
what each needs to build and run.
