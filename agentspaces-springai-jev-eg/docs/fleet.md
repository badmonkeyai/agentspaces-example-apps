# What is in the fleet

Written for: developers who want to know which peer holds which key and runs which agent.

Nine Spring Boot applications in one JVM, each a separate peer with its own identity, joined
to one group (`jev-fleet`) over loopback TCP. The demo binds ports 7711 to 7719 in the order of
`JevFleet.PEERS`, with `model-server` as the seed on 7711, and the console serves HTTP on 7595.
Ten agents of six classes run on the nine peers: two drafters, one judge, one council lead,
three councillors, two billing clerks, and one quality reducer. Closing a peer's context is the
event the fleet sees when a process dies.

| Peer | Holds | Agents | What it shows |
|---|---|---|---|
| `model-server` | the Anthropic key; its pinned identity is the one the `model-serve` grant names | `ModelServer` (a library lifecycle bean, not an `@AgentSpec` agent) serving `claude-haiku-4-5-20251001` | Model access as a fleet service; the only peer that can answer a model request. A single instance: while it is down no draft completes |
| `drafter-a`, `drafter-b` | no key | `Drafter`: `@SpaceTake` on `inbox` over `FleetChatModel` | A model worker under a 20 s take lease, with a model wait of at most 15 s. The test kills whichever one takes the first ticket; the other finishes it when the lease lapses |
| `judge-lead` | the TypeSafe key | `Judge`: `@SpaceNotify` on `drafts`; `Council.Lead`: `@Propose`, `@OnDecision`; a `Council.Councillor` | The typed questions and the verdict, written back as signed entries; the retry ticket; the billing case; the escalation cue. A single instance: while it is down nothing is judged and no vote reaches its quorum of three |
| `judge-b`, `judge-c` | the TypeSafe key | a `Council.Councillor` each: `@Ballot` on `council` | One Jev question and one signed ballot per peer, from one concern each |
| `billing-a`, `billing-b` | the ordered log | `Billing.Clerk`: `@OrderedTake` on `billing` | Two clerks race for every case; the Raft log commits exactly one. Raft commits on a majority, so the desk of two commits only while both clerks are up; a third clerk would let one die |
| `console` | the fleet console | `Quality`: `@SpaceReduce` on `verdicts`; `Ledger` | The running score per department, and the ledger with every record's signer. A single instance: the reduce and the ledger view stop while it is down, and the entries stay |

Spaces: `inbox` (tickets, taken under lease), `drafts` (drafts, the judge's cue), `verdicts`
(judgments, approved replies, escalation cues and decisions, receipts, quality scores),
`council` (the vote's proposals and ballots), `billing` (billing cases, taken through the
ordered log), `model-requests` (the drafters' prompts and the model server's answers).

The flow of one ticket:

```
console ──Ticket──▶ inbox ──take──▶ Drafter ──ModelRequest──▶ model-requests ──take──▶ ModelServer (Haiku)
                                      │◀──────────────────────ModelResponse────────────────────┘
                                      └──Draft──▶ drafts ──notify──▶ Judge (Jev: Noul, Choice, Score, JevJudge)
                                                                      ├── Judgment, QualitySample ──▶ verdicts ──take──▶ Quality (reduce)
                                                                      ├── failed: Ticket(attempt+1, feedback) ──▶ inbox
                                                                      ├── passed: Reply ──▶ verdicts; billing: BillingCase ──▶ billing ──ordered take──▶ Clerk ──Receipt──▶ verdicts
                                                                      └── very angry: Escalation ──▶ verdicts ──propose──▶ council ◀──ballot×3── Councillors (Jev: Noul) ──decision──▶ verdicts
```
