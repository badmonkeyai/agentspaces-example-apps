# Petclinic fleet documents

The README is short by design: what the clinic is, how to run it, and the coordinates it builds on. Everything else lives here, one topic per document. Read them in the order of the table.

| Document | What it holds |
|---|---|
| [About the petclinic fleet](about.md) | Why this is the example to start with, the guide on the 0.5.0 site, and the libraries it uses. |
| [What it shows](what-it-shows.md) | Service choreography: the nurse, two schedulers, and two vets, each reacting to one kind of entry. |
| [The cast](the-cast.md) | The six peers, their agents, their annotations, and the booking log's three voters. |
| [A representative run](a-representative-run.md) | The demo's output, and why the emergency and urgent cases went to the on-call vet. |
| [What the binder does for you](what-the-binder-does.md) | Delivery once, threads, and write-back: the code the agents never write. |
| [What a restart repairs, and what it does not](restarts.md) | Why a down nurse misses requests while a down scheduler catches up. |
| [No agent cards, on purpose](no-agent-cards.md) | Entry types route the work, so the clinic publishes no cards. |
| [One schedule, two schedulers](one-schedule-two-schedulers.md) | The ordered reduce, the booking log, and why the default settle window was not enough. |
| [Running and testing the clinic](running-and-testing.md) | The commands, the demo's ports, what the flow test asserts, and its measured waits. |
| [Where to take it](where-to-take-it.md) | Real models, new stages, and the next examples to read. |
