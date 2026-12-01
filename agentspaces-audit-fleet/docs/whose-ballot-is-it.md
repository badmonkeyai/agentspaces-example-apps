# Whose ballot is it

Written for: Java developers who want to know how each ballot is attributed to a certified agent key.

Each of the four peers writes its `audit` and `votes` spaces as an agent of its own, named
for the peer (`audit-security`, `audit-licensing`, `audit-privacy`, `audit-lead`), with an
Ed25519 key that the peer certifies (SPEC §4.2). Findings, ballots, adjudications, and the
report therefore read as `AGENT_ATTESTED` at every replica, and a ballot names its
panelist's peer and agent rather than only the host peer. The scanner and the panelist on one
peer share that peer's agent key. The tally counts one ballot per peer (`PEER` granularity,
because the grants name peers), and the voter is the entry's issuer, never a field the ballot
declares, so a member cannot multiply itself by writing under invented names (QA4 A4-7). The
flow test asserts the attribution: every adjudication and the report are issued by
`audit-lead`, and every ballot is attested and comes from one of the three discipline peers.
