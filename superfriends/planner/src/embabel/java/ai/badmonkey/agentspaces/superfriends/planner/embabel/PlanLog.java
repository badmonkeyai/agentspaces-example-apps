package ai.badmonkey.agentspaces.superfriends.planner.embabel;

import com.embabel.agent.api.event.AgentProcessEvent;
import com.embabel.agent.api.event.AgentProcessPlanFormulatedEvent;
import com.embabel.agent.api.event.AgenticEventListener;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;

/**
 * Records every plan Embabel formulates ({@link AgentProcessPlanFormulatedEvent}) and logs it as
 * {@code open -> awaitDecision -> ...}. A listener bean is collected by Embabel's platform, so it
 * must not depend on the platform itself; {@link HallSeat} reads the plans from here.
 */
public final class PlanLog implements AgenticEventListener {

    private static final Logger LOG = LoggerFactory.getLogger(PlanLog.class);

    private final List<String> plans = new CopyOnWriteArrayList<>();

    @Override
    public void onProcessEvent(AgentProcessEvent event) {
        if (event instanceof AgentProcessPlanFormulatedEvent planned) {
            String plan = String.join(" -> ", planned.getPlan().getActions().stream().map(a -> a.getName()).toList());
            plans.add(plan);
            LOG.info("GOAP plan for {} (goal {}): {}", planned.getAgentProcess().getId(),
                    planned.getPlan().getGoal().getName(), plan);
        }
    }

    /** Every plan formulated so far, in order; the first is the one made before any action ran. */
    public List<String> plans() {
        return List.copyOf(plans);
    }
}
