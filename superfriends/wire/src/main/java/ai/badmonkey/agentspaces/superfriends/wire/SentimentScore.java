package ai.badmonkey.agentspaces.superfriends.wire;

import java.time.Instant;

/** A sentiment reading in [-1, 1] over a sample of posts, from one service. */
public record SentimentScore(String inquiryId, String ticker, String service, double score, int sample,
                             Instant asOf) {
}
