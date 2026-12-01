package ai.badmonkey.agentspaces.superfriends.wire;

/** The request the {@code document-digest} service takes from the tasks space. */
public record DocumentDigestRequest(String inquiryId, String ticker, String document) implements ServiceRequest {
    @Override
    public String service() {
        return "document-digest";
    }
}
