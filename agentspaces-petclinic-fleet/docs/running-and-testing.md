# Running and testing the clinic

Written for: Java developers who run the clinic and want to know what its flow test proves.

Requires JDK 21 and Maven. The AgentSpaces 0.7.0 libraries resolve from Maven
Central; no API key and no model are involved.

```
mvn test           # the clinic as a flow test over real TCP
mvn -q exec:java   # the live demo: four pets, six peers, no orchestrator
./run-demo.sh      # the same demo, compiling first
```

The demo binds ports 7781 to 7786, so stop one run before you start another.

The flow test asserts the behavior that matters. It binds both schedulers before the
first visit, and then checks:

- every pet reaches a finished chart, and acuity is assigned from the reason;
- the emergency and urgent cases go to the on-call vet immediately, and the two
  routine visits are shared between the two vets at 09:00 and 09:30;
- every chart names the vet a scheduler booked;
- the book reads `SlotBook(2, 2)` after four folds;
- walk-ins arrive a few seconds apart until both schedulers have booked at least one,
  so the test proves two schedulers folded the one book, not one doing all of it;
- the first scheduler stops, and the second books the next visit, Pip, at the next
  slot from the same book; the first is then bound again;
- at the end, on every one of the six peers: exactly one `SlotBook`, folded exactly
  once per visit; each visit booked once and seen once; the routine slots run from
  09:00 with no slot given twice and none skipped; no `Triage` left over.

Every wait in the test is a ceiling (60 s), not an estimate, and the test prints what
each wait took as `PETCLINIC-MEASURE` lines. Over 20 runs on a laptop the log had a
leader in 1.24 s (worst 1.27 s), the first four charts arrived 1.24 s after the
requests (worst 1.26 s), each walk-in was booked and charted in 0.5 s (worst 0.8 s),
both schedulers had booked after one to five walk-ins, and the whole test took 10.7 s
(worst 22.0 s). Run it with `-Dpetclinic.trace=true` to print the reduce's ticket
and fold decisions with timestamps.

`BookingLogRenewalTest` takes one triage through the log with three voters, renews the
take after every voter's log has applied it, and checks that the renewal reaches every
voter and that the other scheduler takes nothing while the renewed lease runs.
