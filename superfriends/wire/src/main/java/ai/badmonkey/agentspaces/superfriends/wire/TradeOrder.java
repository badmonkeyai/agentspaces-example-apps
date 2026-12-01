package ai.badmonkey.agentspaces.superfriends.wire;

/** A paper-trade order, written once per decision, executed exactly once on the ordered log. */
public record TradeOrder(String inquiryId, String ticker, String side, String instrument, int quantity,
                         String decisionId) {
}
