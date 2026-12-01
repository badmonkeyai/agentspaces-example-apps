# The agents are annotations

Written for: Java developers who finished the audit fleet and read the intake fleet last.

The extractor, adjudicator, and auditor are `@SpaceNotify` classes; the extractor's cue is a content-addressed `Scan`, delivered by the binder once the image block is local (QA4 A4-12 made that reliable), and each agent's `@SpaceRef` is its own attested view of the intake space. The adjudicator has two cues, every `Extraction` (to tally) and every `Scan` (to start the scan's review clock), and the auditor's cue is an `ApprovedField`.
