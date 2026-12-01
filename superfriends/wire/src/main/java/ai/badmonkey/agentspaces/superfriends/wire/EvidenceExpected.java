package ai.badmonkey.agentspaces.superfriends.wire;

import java.util.List;

/** The chair's note of how many gather services it asked for an inquiry; the join counts {@link ServiceDone}s by it. */
public record EvidenceExpected(String inquiryId, String ticker, int services, List<String> serviceNames) {
}
