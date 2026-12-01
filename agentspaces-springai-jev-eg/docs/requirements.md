# Requirement to test map

Written for: reviewers who want each requirement tied to what the fleet test asserts.

The requirements are this example's own; every one is covered by
`JevFleetTest.typedJudgmentRunsAcrossTheFleetWithRetriesExactlyOnceBillingAndACouncil`, which
runs the nine peers over TCP on free ports with both fixtures and asserts the rows below in
order.

| Requirement | What the test asserts |
|---|---|
| JV-01 The drafter holds no model credential; only the model-server peer answers model requests | The survivor drafter's context has no `FixtureHaiku` bean and the model-server's has one. The launcher sets `grants.model-serve` on every peer in code; the test prints `ModelServer.served()` and the fixture's call count and does not assert them |
| JV-02 The judge runs the three typed questions and a `JevJudge` verdict per draft | T-1 attempt 1 carries department `billing`, frustration label `Frustrated`, and a verdict summary with `addresses_issue=FAILED`; T-3 carries frustration label `Very angry` |
| JV-03 Judgments are signed, leased entries any peer reads | The ledger, read on the console peer, lists every record with its issuer (`· by`), and the judgment, council and receipt lines name `judge@`, `council-lead@` or `billing-clerk@`. The `AGENT_ATTESTED` level is printed in each line and not asserted |
| JV-04 A failed draft reappears for a second attempt with the feedback, through the space | T-1 attempt 1 `FAILED` with `addresses_issue=FAILED` and non-empty feedback; attempt 2 `PASSED`; two `Draft` entries, attempts 1 and 2; one `Reply` at attempt 2 |
| JV-05 A drafter killed mid-draft loses its lease and the other drafter finishes the ticket; a slow model call cannot outlive the take | The first taker is closed while holding T-1; the `Draft` is by the survivor. The drafters start only because the model wait (15 s) is shorter than the take lease (20 s), which the drafter bean checks; a longer wait fails the fleet's start |
| JV-06 A ticket routed to billing is taken exactly once | One `BillingReceipt` for T-1 and one for T-3 after a settle, by a clerk on `billing-a` or `billing-b` |
| JV-07 A running quality score per department | `DepartmentQuality` billing: 3 judged, 2 passed; technical: 1 judged, 1 passed, each read with `Reductions.current`, the newest accumulator. The ledger prints one `quality` line per department |
| JV-08 A council of three judge peers decides whether a very angry customer gets a person | T-3 scores `Very angry`; `EscalationDecision` is `human` with tally `human=3`, exactly once |
| JV-09 The TypeSafe key lives on the judge peers only | The survivor drafter's context has no `FixtureJev` bean; the judge-lead's has one |
| JV-10 No keys needed; live when set | The test runs both fixtures; `JevFleet.main` adds the live profiles when the environment variables are set (not asserted) |
