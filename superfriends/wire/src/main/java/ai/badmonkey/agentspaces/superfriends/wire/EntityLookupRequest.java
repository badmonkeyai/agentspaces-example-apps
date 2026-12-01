package ai.badmonkey.agentspaces.superfriends.wire;

/** The request the {@code entity-lookup} service takes from the tasks space. */
public record EntityLookupRequest(String inquiryId, String ticker) implements ServiceRequest {
    @Override
    public String service() {
        return "entity-lookup";
    }
}
