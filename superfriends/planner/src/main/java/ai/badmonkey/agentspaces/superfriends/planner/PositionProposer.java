package ai.badmonkey.agentspaces.superfriends.planner;

import ai.badmonkey.agentspaces.agent.annotation.Propose;
import ai.badmonkey.agentspaces.spring.SpaceAgent;
import ai.badmonkey.agentspaces.superfriends.wire.EvidenceJoined;
import ai.badmonkey.agentspaces.superfriends.wire.Hall;

import java.util.Locale;

/**
 * The motion (CONTRACT.md section 7 item 3): one proposal {@code position:<inquiryId>} per joined
 * evidence record, buy/sell/hold, one ballot per vendor peer. The question is machine-readable so
 * a ballot agent parses the ticker and the inquiry from it.
 */
@SpaceAgent(name = "position-proposer", description = "Puts the position on a ticker to the analysts",
        goals = {"open positions"})
public class PositionProposer {

    @Propose(space = Hall.INQUIRIES, vote = Hall.VOTES, prefix = Hall.POSITION_PREFIX, key = "inquiryId",
            options = {Hall.BUY, Hall.SELL, Hall.HOLD}, quorum = Hall.QUORUM, lease = "30m",
            description = "Opens the buy/sell/hold vote on an inquiry's evidence")
    public String open(EvidenceJoined evidence) {
        return question(evidence);
    }

    public static String question(EvidenceJoined e) {
        return "ticker=" + e.ticker() + ";inquiry=" + e.inquiryId() + ";findings=" + e.findings()
                + ";sentiment=" + String.format(Locale.ROOT, "%.3f", e.sentiment());
    }
}
