package ai.badmonkey.agentspaces.superfriends.wire;

/** The request the {@code buzz} service takes from the tasks space. */
public record BuzzRequest(String inquiryId, String ticker) implements ServiceRequest {
    @Override
    public String service() {
        return "buzz";
    }
}
