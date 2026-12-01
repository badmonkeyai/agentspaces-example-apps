# Evidence is counted per member

Written for: Java developers who want to know how the quorum counts authenticated extractions, one per member.

The adjudicator's quorum is over *authenticated* extractions: the voter is the
extraction's issuer (read with `readAllIssued`), never the `extractor` name the entry
declares, and one member is one vote: an extractor that writes the same field twice, or
under two invented names, counts once. Every agent signs with a peer-certified key of its
own, so each link of the provenance chain (scan, extraction, approval, review item,
filing) is `AGENT_ATTESTED`, and `Filing.contributingExtractors` names authenticated
agents. The flow test `aRogueExtractorWritingUnderTwoNamesCountsOnce` pins the counting
rule; before it, a single rogue extractor could approve a wrong value alone (QA4 A4-7).

The auditor applies the same discipline to the next link. It reads `ApprovedField` with
`readAllIssued` and files only from entries whose issuer is the adjudicator's agent id,
signed under the adjudicator's own certified key; the `decidedBy` field of a record is a
label and the auditor ignores it. The id comes from the caller: `runAuditor(peer,
adjudicatorId)`, with `IntakeFleet.adjudicatorId(peer)` for a peer in the same JVM. An
`ApprovedField` that any other member writes is not counted, which
`theAuditorFilesOnlyFromApprovalsTheAdjudicatorIssued` pins: a forger approves what the
readers misread, and the scan still goes to a person.

`Filing.contributingExtractors` lists the authenticated issuers whose extraction agrees
with a filed value, one ballot per issuing peer, and leaves the dissenters out
(`aFilingListsOnlyTheExtractorsThatAgreed`). An approval records how many extractors
agreed (`votes`); the extractions travel separately from the approval, so the auditor
waits up to 10 s for its own replica to show that many agreeing extractions before it
files.
