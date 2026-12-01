package ai.badmonkey.agentspaces.superfriends.wire;

import java.time.Instant;

/** The execution of a {@link TradeOrder} against the paper book. */
public record Fill(String inquiryId, String ticker, String side, int quantity, double price, String filledBy,
                   long logIndex, Instant asOf) {
}
