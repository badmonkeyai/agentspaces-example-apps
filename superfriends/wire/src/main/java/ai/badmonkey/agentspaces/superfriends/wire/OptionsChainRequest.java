package ai.badmonkey.agentspaces.superfriends.wire;

/** The request the {@code options-chain} service takes from the tasks space. */
public record OptionsChainRequest(String inquiryId, String ticker) implements ServiceRequest {
    @Override
    public String service() {
        return "options-chain";
    }
}
