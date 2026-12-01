package ai.badmonkey.agentspaces.superfriends.planner;

import ai.badmonkey.agentspaces.superfriends.wire.Inquiry;
import ai.badmonkey.agentspaces.superfriends.wire.Services;

import java.util.List;
import java.util.Set;

/**
 * The seam between the chair and its planner. The chair gathers the world state (which gather
 * services have a live card, which the graph says are fresh) and the planner decides which to
 * ask. {@link RulePlanning} is the hand-written rule; the Embabel profile supplies a GOAP planner
 * behind the same interface, so nothing else on the peer changes.
 */
@FunctionalInterface
public interface Planning {

    /**
     * @param inquiry   the inquiry being planned
     * @param available the gather services with a live card, in catalogue order
     * @param fresh     the service names whose knowledge about the ticker is fresher than the inquiry's
     *                  {@code maxAgeMinutes}, per the graph's coverage answer
     * @return the services to ask, in the order to ask them; empty abandons the inquiry
     */
    List<Services.Spec> plan(Inquiry inquiry, List<Services.Spec> available, Set<String> fresh);
}
