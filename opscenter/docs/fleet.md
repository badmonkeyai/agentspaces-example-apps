# What is in the fleet

Written for: developers who want to know which peer runs which agent, and why.

Twelve peers in one JVM, each a separate `PeerNode` with its own identity, joined to one
group with six spaces. Closing a peer is the event the fleet sees when a process dies.

| Peer | Agents | Annotation | What it shows |
|---|---|---|---|
| `triage-a`, `triage-b` | `Triage` | `@SpaceTake` on `incidents` | A model worker under a 15 second lease. The demo kills whichever one takes the first incident, mid-job and before it consults the model; the other finishes. |
| `staff` | `Assets`, `Remediation`, `Dispatcher`, `Recorder` | `@SpaceNotify` on `incidents` and `evidence` | Choreography: each reacts to the entry it understands and writes the next one. The dispatcher places an order only for an approval the panel approved, and the recorder closes an incident the panel rejected as rejected. |
| `risk-lead` | `RiskPanel.Lead` | `@Propose`, `@OnDecision` | Opens a quorum vote per proposal and records the decision with its tally. |
| `judge-security`, `judge-change`, `judge-ops` | `RiskPanel.Judge` | `@Ballot` on `reviews` | One signed ballot each, from one concern each. Change control dissents on irreversible actions. |
| `exec-a`, `exec-b`, `exec-c` | `Operations.Executor` | `@OrderedTake` on `actions` | Three race for every order; the Raft log commits exactly one. |
| `console` | `Operations.WatchOfficer`, the fleet console | `@SpaceNotify` | Human authority: approval is a signed note, from the console or the simulated officer, and only for what the panel approved. |
| `planner` | none | `RemoteActions`, `EmbabelRemoteActions` | The fleet's cards as invocable actions and as a generated Embabel agent, each action awaiting its result in the space its agent writes to. |

Spaces: `incidents` (leased takes), `evidence` (everything learned, decided, approved and
executed), `reviews` (the vote capability), `actions` (the ordered log), `fleet-control`
and `c2-audit` (the console's directives and audit trail). Strategies are the default
lease race everywhere; exactly-once comes from the ordered-take coordinator the executor
peers register, as in example 12.

`fleet-control` stays because the console needs it. Whenever command-and-control is on, the
console shows a "Broadcast directive" form (PAUSE, RESUME, DRAIN), and the form writes a
`Directive` into that space; without the space it answers "no control space". No agent in
this app attaches a `DirectiveGate`, so a directive is written and audited and nothing
honors it. A fleet that wants pause and drain from the console attaches a gate to each
worker.
