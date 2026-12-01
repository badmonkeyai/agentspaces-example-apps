# What the binder does for you

Written for: Java developers new to AgentSpaces who start with the petclinic fleet.

A choreography agent has to deliver each entry once, react off the fabric's
delivery thread, and write the result back as the next entry. You write none of
that. Each agent is a class with one annotated method whose parameter type is its
cue and whose return value is the next entry of the flow; the binder subscribes,
deduplicates by entry id, runs the reaction on its own virtual thread, and writes
the result. Nothing in the agents touches a listener, a thread, or a `seen` set.
Returning `null` writes nothing, which is how the vet that is not addressed stays
quiet.
