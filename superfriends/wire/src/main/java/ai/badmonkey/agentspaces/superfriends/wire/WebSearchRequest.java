package ai.badmonkey.agentspaces.superfriends.wire;

/** The request the {@code web-search} service takes from the tasks space. */
public record WebSearchRequest(String inquiryId, String ticker, String query) implements ServiceRequest {
    @Override
    public String service() {
        return "web-search";
    }
}
