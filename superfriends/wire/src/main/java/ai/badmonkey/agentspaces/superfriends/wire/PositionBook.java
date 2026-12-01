package ai.badmonkey.agentspaces.superfriends.wire;

/**
 * The running paper position per ticker: the {@code @SpaceReduce} accumulator over fills.
 * {@code lastInquiryId} and {@code lastFillBy} name the fill that produced this state, so a reader
 * reacting to the book knows which inquiry's order just landed and which desk executed it.
 */
public record PositionBook(String ticker, int quantity, int fills, double notional, String lastInquiryId,
                           String lastFillBy) {
}
