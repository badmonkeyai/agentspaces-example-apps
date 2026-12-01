# What it shows

Written for: Java developers new to AgentSpaces who start with the petclinic fleet.

The whole clinic is *service choreography*. There is no orchestrator, no work
queue, and no dispatcher. Each agent watches for the one kind of entry that is its
cue, and reacts by writing the next kind of entry, which is, in turn, some other
agent's cue. Work flows through the clinic because each stage knows only what to
watch for and what to produce.

```
  owner writes  VisitRequest -> nurse writes Triage -> a scheduler writes
  Appointment -> the booked vet writes VisitRecord
```

Every arrow is an annotated method on an ordinary object, and the agents never
call one another:

1. **The triage nurse** (`@SpaceNotify`) watches for `VisitRequest`s. When one
   appears it reads the reason, assigns an acuity (routine, urgent, or emergency),
   and writes a `Triage`. It never calls the scheduler; it just writes.
2. **Two schedulers** (`@SpaceReduce(mode = ORDERED)`), on two peers, fold each
   `Triage` into the clinic's one schedule. Urgent and emergency cases go to the
   on-call vet immediately; routine cases are shared round-robin between the vets at
   the next open half-hour slots. The scheduler that folds a triage writes its
   `Appointment` and signs it in `bookedBy`. The only mutable state in the clinic,
   the slot book, is a `SlotBook` entry in the clinic space that the reduce advances
   once per triage. Both schedulers run at once and book from that one book, and a
   restarted scheduler continues where the book says. A small ordered log, the
   booking log, decides which scheduler holds the book at any moment (see [One schedule, two schedulers](one-schedule-two-schedulers.md)).
3. **Each vet** (`@SpaceNotify`) watches for `Appointment`s. Both vets see every
   appointment the space fans out; each simply ignores the ones not addressed to
   it. That is all "routing" is here: a field on an entry and a guard in a
   method. The addressed vet writes the finished `VisitRecord`, the chart.

Because the space is replicated, each agent runs its own copy and reacts to
entries as they arrive over the fabric. The same code runs unchanged whether the
agents are threads on your laptop or processes on different machines.
