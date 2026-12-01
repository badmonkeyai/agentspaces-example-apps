package ai.badmonkey.agentspaces.superfriends.wire;

import java.time.Instant;

/** A person's (or the simulated operator's) signed approval of a decision before the desk executes it. */
public record Approval(String inquiryId, String decisionId, String approvedBy, Instant asOf) {
}
