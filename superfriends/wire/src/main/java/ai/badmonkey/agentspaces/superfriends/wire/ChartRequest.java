package ai.badmonkey.agentspaces.superfriends.wire;

/** The request the {@code chart} service takes from the tasks space. */
public record ChartRequest(String inquiryId, String ticker) implements ServiceRequest {
    @Override
    public String service() {
        return "chart";
    }
}
