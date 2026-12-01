# What it shows

Written for: Java developers who finished the audit fleet and read the intake fleet last.

The whole pipeline is service choreography over one replicated,
content-addressed space, and every stage is a signed, leased entry:

1. **Intake.** Scans land as `Scan` entries. The page image is larger than the
   64 KiB inline limit, so the space stores the encoded record as a block named
   by its hash (a `z...` CID) and replicates only the signed reference, the
   entry's `payloadRef`. That CID names the encoded record (the image plus
   `scanId`, `truth` and `difficulty`), so it differs from the CID of the image
   alone. The filing records the image's own CID, which anyone holding the scan
   can recompute and which is the head of the provenance chain.
2. **Extraction.** Several extractor agents of differing skill each read every
   scan's fields independently and write a confidence-scored `Extraction` per
   field. They never *take* the scan, so the whole pool works the same
   difficult document in parallel. Because the scan is content-addressed, the
   space fetches the image block in the background, checks it against its hash
   and then delivers the `Scan` to the extractor: content addressing for free,
   one block from the writer or a member that already holds it. This app
   attaches only the block exchange, which carries a record up to the block cap
   (8 MiB less 64 KiB). Where the content swarm is attached to a space
   (`agentspaces.content.enabled` on a starter host, `.bulk(...)` on the space
   builder), a payload above 4 MiB travels as an artifact of the swarm instead
   (SPEC v0.1.23 §7.1); this app does not use the swarm.
3. **Adjudication.** The adjudicator tallies the extractions per field. A value
   a quorum of extractors agree on, at sufficient confidence, becomes an
   `ApprovedField`; a field the pool cannot agree on becomes a `ReviewItem`
   routed to a human once all the expected extractors (three in the demo) have
   weighed in, or once 10 s have passed since the adjudicator first heard of
   the scan, whichever comes first. This is a quorum vote whose ballots are the
   signed evidence itself: the extractions are the votes. The demo uses a
   quorum of 2 and a mean confidence of at least 55.
4. **Compliance.** The auditor assembles a `Filing` once the adjudicator has
   approved every field of a scan. It files only from approvals whose
   authenticated issuer is the adjudicator, and it records the scan's content
   hash, the extractors that agreed with the filed values (the authenticated
   issuers, dissenters left out), and the field values, all under its own
   signature.

The result: every filing traces to a content hash, signed extractions, and a
signed auditor decision, so the fleet's work product *is* the audit trail. A
crashed extractor simply stops contributing: what it already wrote stays
until its lease lapses, and it adds no ballot to later scans. A scan the
remaining extractors cannot settle waits for the missing ballot for 10 s and
then goes to a person, so a dead extractor delays a hard scan by that wait and
never strands it. Leases govern how long PII-bearing scans stay visible in the
fleet (a scan's block can outlive its entry in the in-memory block store until
the store needs the room).

## The review wait

The adjudicator starts a clock for each scan when it first hears of it, from
the `Scan` or from the scan's first `Extraction`, whichever reaches its peer
first. The wait, `IntakeFleet.REVIEW_WAIT`, is 10 s. That is the group's member
TTL in `startPeer` and the same 10 s the auditor allows for a scan's block to
arrive: an extraction takes milliseconds, so an extractor silent for that long
is down, and the membership view has dropped a dead one by then. When the clock
runs out, each field of the scan that has no outcome yet becomes a `ReviewItem`
whose reason says how many extractors answered, for example
`2/2 agreed, confidence 38, 2 of 3 extractors answered within 10 s`. A scan that
no extractor answers at all produces review items too, with an empty best guess
and the reason `0/0 agreed, confidence 0, 0 of 3 extractors answered within 10 s`.
The wait does not delay a scan whose extractors all answer, since the existing
rule (every expected extractor has weighed in) fires first. Close the binding
that `runAdjudicator` returns to stop the clocks.
