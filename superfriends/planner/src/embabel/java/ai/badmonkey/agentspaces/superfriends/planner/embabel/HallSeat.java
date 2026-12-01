package ai.badmonkey.agentspaces.superfriends.planner.embabel;

import ai.badmonkey.agentspaces.embabel.EmbabelRemoteActions;
import ai.badmonkey.agentspaces.superfriends.planner.embabel.HallPlanner.Question;
import ai.badmonkey.agentspaces.superfriends.planner.embabel.HallPlanner.Verdict;
import com.embabel.agent.core.ActionInvocation;
import com.embabel.agent.core.Agent;
import com.embabel.agent.core.AgentPlatform;
import com.embabel.agent.core.AgentProcess;
import com.embabel.agent.core.ProcessOptions;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.time.Duration;
import java.util.List;
import java.util.Objects;

/**
 * Runs the planner: one planning space over the local {@link HallPlanner} and the generated fleet
 * agent, one agent process per question. The plan Embabel formulates is logged as it is made (by
 * {@link PlanLog}) and the path it actually ran is logged from the process history, so the two can be
 * compared.
 */
public final class HallSeat {

    private static final Logger LOG = LoggerFactory.getLogger(HallSeat.class);
    public static final String SEAT_AGENT = "hall-seat";

    private final AgentPlatform platform;
    private final EmbabelRemoteActions bridge;
    private final EmbabelProperties settings;
    private final PlanLog plans;

    public HallSeat(AgentPlatform platform, EmbabelRemoteActions bridge, EmbabelProperties settings, PlanLog plans) {
        this.platform = Objects.requireNonNull(platform, "platform");
        this.bridge = Objects.requireNonNull(bridge, "bridge");
        this.settings = Objects.requireNonNull(settings, "settings");
        this.plans = Objects.requireNonNull(plans, "plans");
    }

    /** Every plan formulated so far, in order; the first is the one made before any action ran. */
    public List<String> plans() {
        return plans.plans();
    }

    /** Waits for the report card and its generated action on the platform (bounded by {@code card-wait}). */
    public boolean awaitFleet() throws InterruptedException {
        boolean ready = HallBridge.awaitReport(bridge.actions(), platform, settings.cardWait());
        LOG.info("fleet actions discovered: {}; report action deployed: {}; platform actions: {}",
                bridge.actions().available().size(), ready, HallBridge.actionNames(platform));
        return ready;
    }

    /** Plans and runs the question to a verdict. */
    public Verdict ask(Question question) {
        Agent seat = platform.createAgent(SEAT_AGENT, "superfriends",
                "Briefs a question about a ticker with the superfriends hall");
        AgentProcess process = platform.createAgentProcessFrom(seat, ProcessOptions.DEFAULT, question);
        process.run();
        LOG.info("process {} ran: {}", process.getId(),
                String.join(" -> ", process.getHistory().stream().map(ActionInvocation::getActionName).toList()));
        Verdict verdict = process.last(Verdict.class);
        if (verdict == null) {
            throw new IllegalStateException("the planner did not reach a verdict; status " + process.getStatus()
                    + ", last result: " + process.lastResult());
        }
        return verdict;
    }

    /** How long the whole run may take at most, for a caller that wants to bound it. */
    public Duration budget() {
        return settings.cardWait().plus(settings.decisionTimeout()).plus(settings.actionTimeout());
    }
}
