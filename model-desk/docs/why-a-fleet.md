# Why a fleet

This document sets out what an AgentSpaces fleet adds to one Spring AI `ModelGraphAgent`, and what the demo shows for each.

`ModelGraphAgent` gives one model a graph to drive: tool loops, parallel branches, interrupts for people, and a
checkpoint after every step. The fleet turns those into properties of the whole system, with the graph left as it is:

| What the fleet adds | What the demo shows |
|---|---|
| **Durable across machines, and the meter proves it.** The checkpoint lives in a shared space, a lease decides who owns the case, and every model call is metered under the case's run. | A replica gets `kill -9` mid-case; another finishes it. The killed run and a calm run both make **5 model calls, 1,405 tokens**, and open one ticket. |
| **Models as fleet resources.** The desk asks for `desk-model` by name; any framework can serve it, and servers come and go. | A Spring AI and a LangChain4j server both serve it. One leaves mid-case and the other carries the rest; three reviewers vote, and the graph goes on with the **first two in under a second**. |
| **Rules and people outside the graph.** The limit is a signed rule book naming a desk of people, not a constant in the code. | A 180 EUR refund waits for a person; the replica that asked leaves; the other resumes **0.7 s after the decision**. Rule version 2 is in force on three JVMs **0.12 s** after it is published, with no redeploy. |
| **Defense in depth, where the money moves.** A guardrail, a rule check on the desk, and a gate on the peer that writes the refund. | A prompt injection costs **0 model calls**. A model talked up to 1,800 EUR still refunds **180**, the amount the person approved, even with the desk's check switched off. |
