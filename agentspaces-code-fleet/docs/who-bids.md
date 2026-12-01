# Who bids, and who is believed

Written for: Java developers who want to know which peers bid and how a change's author is proved.

Only the coders carry a bid function; the coordinator and the reviewers never take from
the AUCTION space and are built without one (a space accepts one bid function per peer,
so a placeholder on a non-bidder would block the coder that needs the slot). Every agent
signs its changes with a peer-certified key of its own (`renewingSubordinate`, a
certificate that renews at half of 24 h). The demo prints each change's authenticated
issuer (`readAllIssued`) and its attestation beside the `byAgent` label the change
declares. The label is only a claim, and the test checks that it agrees with the
issuer, which is the evidence.
