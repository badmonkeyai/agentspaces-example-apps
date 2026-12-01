# The agents are annotations

Written for: Java developers who finished the code fleet and read the audit fleet next.

The scanners are `@SpaceNotify` classes reacting to the target; the panelists are `@Ballot` classes — their cue is the vote's own proposal, so a ballot is never refused as unknown and no wait or voted-set is needed; the lead is an `@OnDecision` class, adjudicating a finding the moment its vote closes.
