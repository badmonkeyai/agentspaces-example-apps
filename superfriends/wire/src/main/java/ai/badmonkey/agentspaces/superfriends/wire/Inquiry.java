package ai.badmonkey.agentspaces.superfriends.wire;

import java.time.Instant;

/**
 * A question put to the hall about one ticker. {@code maxAgeMinutes} is how fresh the knowledge
 * must be for the chair to skip a service (the recall rule); {@code preferredModel} is the model
 * the chair's own calls route to (any served model name, or empty for the default).
 */
public record Inquiry(String inquiryId, String ticker, String question, int maxAgeMinutes,
                      String preferredModel, String openedBy, Instant asOf) {
}
