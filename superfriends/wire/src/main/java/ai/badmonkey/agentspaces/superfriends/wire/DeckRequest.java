package ai.badmonkey.agentspaces.superfriends.wire;

/** The request the {@code deck} service takes from the tasks space. */
public record DeckRequest(String inquiryId, String ticker) implements ServiceRequest {
    @Override
    public String service() {
        return "deck";
    }
}
