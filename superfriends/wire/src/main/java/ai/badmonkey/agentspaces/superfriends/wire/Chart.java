package ai.badmonkey.agentspaces.superfriends.wire;

import java.time.Instant;

/** A rendered figure as SVG text. */
public record Chart(String inquiryId, String ticker, String title, String svg, Instant asOf) {
}
