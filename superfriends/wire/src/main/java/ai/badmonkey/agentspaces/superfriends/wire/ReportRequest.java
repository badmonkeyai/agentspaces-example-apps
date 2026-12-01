package ai.badmonkey.agentspaces.superfriends.wire;

/** The request the {@code report} service takes from the tasks space. */
public record ReportRequest(String inquiryId, String ticker) implements ServiceRequest {
    @Override
    public String service() {
        return "report";
    }
}
