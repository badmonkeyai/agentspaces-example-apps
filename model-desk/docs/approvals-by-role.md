# A rule can name a role

This document shows how a refund rule names a role instead of a desk, so that a role holder approves the refund directly.

The refund rule in [the four moments](the-four-moments.md) names a desk of people: a desk application receives the request and manages the approval. A rule
can name a role instead, and then whoever holds the role approves, edits or performs the refund directly, with no desk,
quorum or ballot. Only the group's warrants can prove a role, so this needs a warranted group (`--approve-by-role`):

```
founder (this JVM)  signs the group's founding; the role book names refund-lead; grants it to one plain peer
rules issuer        refunds over 100 EUR need role:refund-lead
desk replica        check: needs a holder of refund-lead  ->  approve ⏸  (no desk is asked)
role holder         RoleDecisions.decide(...)  ->  a signed decision in the rules' space
tools peer's gate   admits the refund: the decision's writer holds refund-lead, bound to this refund, used once
```

`RuleNodes.approve("approve", Refund.class)` is the same step for both kinds of approver. A holder that edits the amount
binds the approval to the edited refund, and the desk settles that amount (`RuleApproval.orDraft`).
`ModelDeskTest.withWarrantsOnARoleHolderApprovesAnEditedRefundAndTheMicronautGateAdmitsIt` shows that: the holder
approves 150 for a 180 EUR case, and the Micronaut tools peer writes 150.
