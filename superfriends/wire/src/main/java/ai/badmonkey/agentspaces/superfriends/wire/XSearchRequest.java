package ai.badmonkey.agentspaces.superfriends.wire;

/** The request the {@code x-search} service takes from the tasks space. */
public record XSearchRequest(String inquiryId, String ticker, String query) implements ServiceRequest {
    @Override
    public String service() {
        return "x-search";
    }
}
