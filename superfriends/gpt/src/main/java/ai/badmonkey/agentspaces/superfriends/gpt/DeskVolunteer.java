package ai.badmonkey.agentspaces.superfriends.gpt;

import ai.badmonkey.agentspaces.agent.annotation.SpaceNotify;
import ai.badmonkey.agentspaces.spring.SpaceAgent;
import ai.badmonkey.agentspaces.superfriends.wire.Fill;
import ai.badmonkey.agentspaces.superfriends.wire.Hall;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * The desk volunteer (CONTRACT.md section 9): its card is how the other desk peers find this
 * one when they form the ordered log over {@code orders}. The notify is harmless by design.
 */
@SpaceAgent(name = Hall.DESK_GPT, description = "Volunteers this peer for the orders desk and logs fills", goals = {"desk"})
public class DeskVolunteer {

    private static final Logger log = LoggerFactory.getLogger(DeskVolunteer.class);

    @SpaceNotify(space = Hall.ORDERS, description = "Logs every fill on the desk")
    public void onFill(Fill fill) {
        log.info("desk: fill {} {} x{} @ {} by {} (log index {})", fill.side(), fill.ticker(), fill.quantity(),
                fill.price(), fill.filledBy(), fill.logIndex());
    }
}
