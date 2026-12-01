package ai.badmonkey.agentspaces.superfriends.wire;

/** The request the {@code social-sentiment} service takes from the tasks space. */
public record SocialSentimentRequest(String inquiryId, String ticker) implements ServiceRequest {
    @Override
    public String service() {
        return "social-sentiment";
    }
}
