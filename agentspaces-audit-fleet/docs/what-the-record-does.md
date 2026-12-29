# What the record does and does not do

Written for: Java developers who would keep an audit record past the demo: leases, the quorum, and one target at a time.

Every record here carries a two-hour lease, so the proposals, ballots, adjudications and the
report lapse from every replica two hours after they are written; copy them out if the audit
has to last longer. The target CID (the CID of the block that holds the `AuditTarget`, as the
target's entry carries it) is written by the lead into each adjudication and the report, and a
ballot does not carry it. The quorum is a fixed count of three peers: with a panelist missing the
votes stay open, and a panelist or lead bound after the proposals were written does not act on
them. A granted peer counts only while it is an admitted member in the counting replica's view,
so a panelist peer that leaves the group stops counting once the membership drops it (see the
guide for a recorded run). One proposal exists per finding id, so a group audits one target at a
time. Agent cards and the vote advertisement carry a 15-minute lease; each peer re-publishes
them from its tick every five minutes. The [audit fleet guide](https://badmonkey.ai/agentspaces/examples/audit-fleet-guide.html)
on the AgentSpaces site shows each of these in a recorded run.
