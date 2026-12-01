# What it shows

Written for: Java developers who finished the petclinic fleet and read the code fleet next.

Two replicated spaces carry the work, each using a different conflict strategy to
model a different coordination problem:

1. **Allocation is an auction.** The **issues** space runs the `AUCTION` strategy.
   Every coding agent prices each issue through its own bid function (a cost model
   over the agent's expertise and the issue's difficulty), and the space allocates
   each issue to the lowest bidder during a 250 ms settle window. A specialist's
   no-mismatch bid on an issue in its area beats a generalist's, so work routes to
   competence without a scheduler deciding it. The winning `CodeChange` is recorded
   as the auction's completion, so the issues space doubles as the allocation ledger.

2. **Review is a race.** The **changes** space runs `LEASE_RACE` (the builder
   default) with a 150 ms settle window. Any idle reviewer takes a completed change,
   approves or rejects it, and on approval records a `CiResult`. Whichever reviewer
   is free grabs the next change; none is assigned.

3. **Death is survivable.** Both takes are leased (5 s). A coder or reviewer that
   dies mid-task simply lets its lease lapse, and the in-flight issue or change
   reappears for another agent. The demo kills the cheap "sweeper" on its third
   take, after two completed changes. Its orphaned issue is picked up and completed
   by whoever bids next, at a higher cost, because only penalty-bidders remain,
   which is exactly the right economic signal. The demo's closing lines report what
   happened: the issue the sweeper died on, its own bid for it, and the coder that
   finished it (or that nobody died, if the sweeper never reached a third take).

One behavior to know: an AUCTION space can displace a holder after its settle window. A
coder may counter-claim a held issue with a strictly lower bid while the holder's window is
open, and the claim travels by gossip, so it can reach the holder after the window has closed.
The lattice then gives the issue to the lower bid. The displaced coder checks before it acts:
after its work it calls `TakeContext.current().ifPresent(TakeContext::renew)`, and `renew`
throws a `LeaseExpiredException` when the claim in force is no longer its own. The binder logs
the failed action (a WARNING in the output), and the coder writes no review copy and no result
and goes back to polling, so reviewers see one copy per issue and write one `CiResult`. The
check leaves the few milliseconds between the renew and the completion open, so the demo's
progress loop and the flow test both count distinct issue ids, and a duplicate can neither end
the wait early nor stand in for a missing issue.

The result is a self-balancing fleet: capacity finds the work that fits it, the
work survives the workers, and the whole allocation is legible after the fact from
the issues space alone. No dispatcher ever held the plan.
