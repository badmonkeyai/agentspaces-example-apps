package ai.badmonkey.agentspaces.superfriends.wire;

import java.time.Instant;

/** The ledger line that closes an inquiry: decided (with the position), or abandoned (with the reason). */
public record InquiryClosed(String inquiryId, String ticker, String outcome, String summary, Instant asOf) {
}
