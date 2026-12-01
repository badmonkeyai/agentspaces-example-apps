package ai.badmonkey.agentspaces.superfriends.wire;

import java.time.Instant;

/** A service's completion marker: how many findings it wrote for the inquiry. */
public record ServiceDone(String inquiryId, String ticker, String service, int findings, Instant asOf) {
}
