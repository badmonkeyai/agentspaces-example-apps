# What a restart repairs, and what it does not

Written for: Java developers who want to know which agents of the clinic survive a restart, and why.

The nurse and the vets use `@SpaceNotify`, which delivers the entries that arrive
after the agent binds. It does not replay what the space already holds. A nurse that
is down when a `VisitRequest` is written therefore never answers it: a nurse bound
again on the same peer finds the request already in its replica, no event fires, and
the request sits out its 4 h lease with no `Triage` behind it. A nurse that starts as
a new process on an empty replica sees a request fire only when the request reaches
that replica after the nurse has bound, a race the clinic does not rely on. A vet that
is down misses its appointments the same way.

The schedulers differ. `@SpaceReduce` sweeps the `Triage` entries already in the space
when it binds, so a scheduler that was down still books them, and the slot book it
reads is an entry that outlives it. With two schedulers, one that stops simply leaves
the other folding. The test covers both: it stops the first scheduler, the second
books the next visit at the next slot from the same book, and the first is bound again
without disturbing the book.

The clinic stays this way on purpose, so the nurse remains a plain reaction. A fleet
that must survive a nurse restart can read the space for unanswered `VisitRequest`
entries when the nurse binds, or make the request stage a `@SpaceTake` so that an
unanswered request reappears for the next nurse.
