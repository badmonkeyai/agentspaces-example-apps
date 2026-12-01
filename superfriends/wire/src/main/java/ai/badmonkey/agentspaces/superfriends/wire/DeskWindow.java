package ai.badmonkey.agentspaces.superfriends.wire;

import java.time.Instant;

/**
 * A deadline on the desk, as a leased entry in {@code orders} (CONTRACT.md section 9): written
 * when a decision waits for an operator's approval ({@code stage = "approval"}) or when an order
 * waits for its fill ({@code stage = "fill"}), with the wait as its lease. Its lapse is the event
 * the planner reacts to when neither came, so the report phase runs without the position rather
 * than never, and nothing blocks while it waits.
 */
public record DeskWindow(String inquiryId, String ticker, String decisionId, String stage, Instant opened) {
    public static final String APPROVAL = "approval";
    public static final String FILL = "fill";
}
