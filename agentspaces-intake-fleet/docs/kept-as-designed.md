# Kept as designed

Written for: Java developers who look for agent cards, wonder why a scan has two CIDs, or would restart a peer.

- **No agent cards.** `startPeer` registers the group with no discovery service, so the
  binder publishes no agent card. The agents find each other by entry type: the adjudicator
  is cued by any `Extraction` or `Scan` that reaches its replica and the auditor by any
  `ApprovedField`, and no agent looks another up. The auditor holds one name, the
  adjudicator's agent id, which its caller passes at bind time, and it uses the id to
  decide whose approvals to believe. Pass a `DiscoveryService` as
  the last argument of `register` to publish cards.
- **Two names for a scan.** The `Scan` entry's `payloadRef` is the CID of the encoded
  record, and `Filing.scanContentHash` is the CID of the image alone. They are different
  blocks with different hashes. The filing carries the second because only the image is
  needed to recompute it.
- **Memory only.** The block exchange uses the default in-memory block store (512 MiB
  quota), and the adjudicator's `decided` set, the auditor's `filed` set and the review
  clocks live in memory. A restarted adjudicator or auditor forgets what it decided, and a
  restarted peer loses the blocks it held.
