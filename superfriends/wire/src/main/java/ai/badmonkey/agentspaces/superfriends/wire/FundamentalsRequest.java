package ai.badmonkey.agentspaces.superfriends.wire;

/** The request the {@code fundamentals} service takes from the tasks space. */
public record FundamentalsRequest(String inquiryId, String ticker) implements ServiceRequest {
    @Override
    public String service() {
        return "fundamentals";
    }
}
