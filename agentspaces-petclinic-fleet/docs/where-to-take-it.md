# Where to take it

Written for: Java developers who want to grow the clinic into a fleet of their own.

This is the skeleton every larger fleet is built on. Swap the canned triage rule
for a real model behind the same `Triage` contract; give the vets real work behind
`VisitRecord`; add a billing agent that watches for `VisitRecord`s and writes an
`Invoice`; a new stage is just a new subscription. When you want allocation by cost
instead of round-robin, reach for the auction (`agentspaces-code-fleet`); when you
want a decision made by a panel, reach for the quorum vote
(`agentspaces-audit-fleet`). They are all this same shape with one more idea added.
