package ai.badmonkey.agentspaces.superfriends.wire;

import java.time.Instant;

/** A slide deck as Marp Markdown (one slide per {@code ---}). */
public record Deck(String inquiryId, String ticker, String markdown, Instant asOf) {
}
