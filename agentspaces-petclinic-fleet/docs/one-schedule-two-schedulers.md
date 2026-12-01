# One schedule, two schedulers

Written for: Java developers who want to know how two schedulers on two peers keep one schedule.

The schedule is one accumulator: with no `key` on the annotation, every `Triage` folds
into one `SlotBook`. The binder serializes the folds of a key with a ticket, a
`JoinTicket` in the space that a scheduler takes before it folds and completes after.
The whole question is how two schedulers on two peers agree on who holds that ticket.

```java
@SpaceReduce(space = CLINIC, name = SLOT_BOOK, mode = SpaceReduce.Mode.ORDERED,
        lease = "30s", accumulatorLease = "7d", produces = Appointment.class)
public Entries book(SlotBook book, Triage triage) { ... }
```

`mode = ORDERED` sends every take the reduce makes (the ticket, each `Triage`, and each
retired book) through the booking log, an `OrderedTakes` coordinator over a three-voter
Raft log registered with `group.ordered(CLINIC, bookingLog)`. The log commits the
claims in one order, every voter applies that order identically, and the first
committed ticket that is still live is the lock. So exactly one scheduler folds at a
time, and each triage is folded once, whichever peer each scheduler runs on. The
scheduler method is the same either way; only the annotation and the peer's wiring
change.

The default, `LEASED`, takes the ticket through the space's claim race: a take writes
a claim and waits one settle window for a rival's. That is exact within one process
and best effort across replicas. The gossip pushes each claim along a tree that prunes
itself, and a peer on a pruned edge gets the claim by a repair that waits at least
500 ms by design, so with two schedulers on two peers, about one run in five both
believed they held the book, folded from the same book, and booked one slot twice. No
settle window closes that; an ordered log does. The clinic therefore leaves the
library's default settle window alone: nothing in it races for a take any more.

Why not `@OrderedTake` on the triage instead? It takes each triage exactly once
through the same log, which stops a triage being booked twice, but it does nothing for
the book. Two schedulers holding two different triages would both read the same
`SlotBook` and both book the same slot. To keep one schedule they would have to take
the book itself as a lock first, which is the ticket `@SpaceReduce` already keeps.
The ordered reduce is the one annotation that says "one schedule, folded by any
number of schedulers".

The price is the log. A scheduler's peer must be a voter, the log needs a leader before
anything is booked (about 1.2 s after startup here), and a peer cut off from a majority
of voters cannot book at all, which is the trade the ordered log sells.

A scheduler holds the book while triages keep arriving within its poll (1 s), then
lets it go. A burst is therefore booked by one scheduler, and the next triage after a
quiet moment is a fresh race between the two. The `bookedBy` field on each
`Appointment` shows who won each one.

**The ticket's renewal (fixed in the core 2026-11-15).** A scheduler renews the ticket's
30 s take lease before each fold. A voter whose log had already applied the ticket's
claim used to refuse that renewal, so a single burst of folds longer than 30 s could let
the other scheduler take the ticket mid-burst. The core now merges the holder's own
renewal of a log-decided claim at every voter and still refuses any other claim at that
epoch, so a long burst keeps its ticket. `BookingLogRenewalTest` asserts it.
