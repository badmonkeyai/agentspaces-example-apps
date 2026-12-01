package ai.badmonkey.agentspaces.superfriends.planner;

import ai.badmonkey.agentspaces.agent.annotation.SpaceNotify;
import ai.badmonkey.agentspaces.spring.SpaceAgent;
import ai.badmonkey.agentspaces.superfriends.wire.Fill;
import ai.badmonkey.agentspaces.superfriends.wire.Hall;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * The planner's desk volunteer (CONTRACT.md section 9): its card is how the other desk peers find
 * this one when they form the ordered log over {@code orders}. The reaction is harmless: it logs fills.
 */
@SpaceAgent(name = Hall.DESK_PLANNER, description = "Volunteers the planner for the orders desk",
        goals = {"form the desk"})
public class DeskVolunteer {

    private static final Logger LOG = LoggerFactory.getLogger(DeskVolunteer.class);

    @SpaceNotify(space = Hall.ORDERS, description = "Logs every fill on the desk")
    public void onFill(Fill fill) {
        LOG.info("fill: {} {} x{} @ {} by {} (log #{})", fill.side(), fill.ticker(), fill.quantity(), fill.price(),
                fill.filledBy(), fill.logIndex());
    }
}
