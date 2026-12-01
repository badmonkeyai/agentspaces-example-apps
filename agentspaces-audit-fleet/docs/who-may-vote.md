# Who may vote

Written for: Java developers who want to know how the VOTE grant fixes the electorate.

The electorate is the three panelist peers. `Panel.generate()` makes their three peer
identities before any peer starts, and every peer builds its `VoteCapability` with a
`MembershipAuthorizer` that holds one `VOTE` grant naming those three peers (the starter's
`agentspaces.security.grants.vote`). A ballot counts only when its issuer's peer is granted and
is an admitted member in the counting replica's view, and a peer outside the grant cannot even
cast through its own capability. A fourth peer can still write a signed ballot into the space
with a capability that has no authorizer; it replicates everywhere and every tally ignores it.
The test `aFourthPeersBallotIsIgnoredAndSec2StaysDismissed` shows it: without the grant that
ballot made `SEC-2` a 2-to-2 tie, which `decision()` resolved as `CONFIRMED` against a recorded
adjudication of `DISMISSED`. The grant is each replica's own configuration, so a replica built
without it would count the fourth ballot.
