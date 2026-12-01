package ai.badmonkey.agentspaces.superfriends.wire;

/** The request the {@code filings} service takes from the tasks space. */
public record FilingsRequest(String inquiryId, String ticker, String form) implements ServiceRequest {
    @Override
    public String service() {
        return "filings";
    }
}
