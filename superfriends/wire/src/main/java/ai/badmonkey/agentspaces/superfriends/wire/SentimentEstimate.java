package ai.badmonkey.agentspaces.superfriends.wire;

import java.time.Instant;

/** The fleet-wide settled average of the sentiment contributions for one inquiry (written once by the chair). */
public record SentimentEstimate(String inquiryId, String ticker, double value, int ticks, Instant asOf) {
}
