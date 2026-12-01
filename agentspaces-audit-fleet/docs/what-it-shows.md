# What it shows

Written for: Java developers who finished the code fleet and read the audit fleet next.

This flagship is the showcase for the `aspace:cap/vote` capability in its
canonical QUORUM mode, where the decision *is* the record:

1. **Scanning is parallel and content-addressed.** The release bundle is larger
   than the 64 KiB inline limit, so it travels by content hash (CID) and the
   space replicates only the record. Each peer fetches the block in the background
   when it learns of the record, and each specialist's `@SpaceNotify` cue fires
   once the evidence is local; the specialist then raises findings in its own
   field. No specialist takes the artifact, so the whole panel scans the same
   bytes at once.

2. **Adjudication is a signed quorum vote.** Every finding becomes a proposal in a
   shared vote space; every specialist writes exactly one signed ballot —
   `CONFIRMED` or `DISMISSED` — and the decision closes when the quorum of the full
   panel (three counted ballots, one per panelist peer) has voted. Only those three
   peers vote: every peer carries a `VOTE` grant that names them, so a ballot from
   any other peer is replicated like any entry and counted for nothing. The tally is
   recomputable by any member that carries the same grant, so the audit conclusion
   carries its own proof.

3. **Cross-discipline trust is what makes peer review real.** A specialist
   confirms a finding outside its own field only to the degree it trusts that
   field's judgment. The security specialist weighs a privacy concern at 0.8 and
   the licensing specialist at 0.5. A finding's fate is the sum of those
   trust-weighted opinions — not a threshold one agent applied alone, and not a
   dispatcher's call.

4. **The verdict rolls up with provenance.** The lead auditor adjudicates each
   finding as its vote closes, recording the verdict and the ballot split against
   the artifact's content hash, and once every finding is decided it assembles an
   `AuditReport` with a release-level risk verdict over the confirmed findings. A
   decision fires once per replica, so the lead keeps every decision it cannot yet
   record (a block or a finding that has not arrived) in a pending map and retries it.

The result: an audit conclusion that is not one tool's opinion but a panel's, with
every confirm and every dissent on the signed record, tied to the exact bytes that
were reviewed.
