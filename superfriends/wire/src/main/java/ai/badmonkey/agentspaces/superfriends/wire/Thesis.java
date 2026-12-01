package ai.badmonkey.agentspaces.superfriends.wire;

import java.time.Instant;
import java.util.List;

/** One analyst's position (buy, sell or hold) with its rationale and the sources it cites. */
public record Thesis(String inquiryId, String ticker, String author, String position, String rationale,
                     double conviction, List<String> citations, Instant asOf) {
}
