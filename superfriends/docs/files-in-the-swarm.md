# Files in the swarm

Written for: developers who want to see how the hall's files travel over the content swarm.

The content swarm (`aspace:cap/content-swarm`, new in AgentSpaces 0.5.0) carries the hall's files.

- A peer publishes a file once. The bytes are hashed in 64 KiB pieces, and a small signed
  manifest, named by a content root (a CID), replicates to the group.
- A member that wants the file fetches its pieces from every holder at once, and checks each
  piece against the manifest. It starts serving the file onward from its first verified piece.
- Nothing sits in the middle: no object store, no tracker.

The swarm is on for gpt, claude, the planner and the inquirer (`agentspaces.content.*` in each
peer's configuration, one file store per peer). grok, search and the graph have no use for it and
leave it off.

## Who publishes and who reads

- **The filing room (gpt).** When the gpt peer is up, `FilingRoom` publishes every fixture filing
  as a plain-text file: the item's narrative, and an exhibit that makes it several pieces long.
  The manifest attrs are `kind=filing`, the ticker, form, section and EDGAR URL. The `filings`
  service's findings cite the EDGAR URL and the file (`swarm:<root>`).
- **The digest reads the files (claude).** `document-digest` finds the ticker's filings by their
  attrs, fetches each one, and digests the narrative. Each claim cites its filing's file. Having
  fetched them, claude holds the filings and serves them too.
- **The file pack.** `report` and `deck` (claude) and `chart` (gpt) publish `dossier.md`,
  `deck.md` and `chart.svg`, and announce each with an `Artifact` record in `reports`. The
  planner's `Archive` fetches every announced file, so the pack outlives its authors. `Inquire`
  collects the pack into `out/<inquiryId>/`.
- **A file outlives its publisher.** The fleet test kills the gpt peer after the first inquiry and
  fetches an ACME filing anyway: claude serves every piece.

With the swarm off on a peer, its services carry on as before: the digest falls back to the
fixture excerpts, and the inquirer saves the dossier from its record.
