package ai.badmonkey.agentspaces.superfriends.wire;

import java.time.Instant;
import java.util.List;

/** The join's output: every expected service reported, and the sentiment estimate if it settled in time. */
public record EvidenceJoined(String inquiryId, String ticker, int findings, List<String> services,
                             double sentiment, boolean sentimentSettled, Instant asOf) {
}
