package ai.badmonkey.agentspaces.superfriends.planner.embabel;

import ai.badmonkey.agentspaces.superfriends.planner.Planning;
import ai.badmonkey.agentspaces.superfriends.planner.RulePlanning;
import ai.badmonkey.agentspaces.superfriends.wire.Inquiry;
import ai.badmonkey.agentspaces.superfriends.wire.Services;
import com.embabel.agent.core.AgentPlatform;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.ObjectProvider;

import java.util.List;
import java.util.Objects;
import java.util.Set;

/**
 * The {@link Planning} seam under the Embabel seat. The gather phase stays the hand-written recall
 * rule (GOAP plans the inquiry's spine, not which street service to ask); what this adds is a line
 * in the log, at every inquiry, of the actions the platform knows at that moment, so a reader can
 * watch the planner's action set grow when a peer (the late web-search peer, say) joins the fleet.
 */
public final class EmbabelPlanning implements Planning {

    private static final Logger LOG = LoggerFactory.getLogger(EmbabelPlanning.class);

    private final Planning rule = new RulePlanning();
    private final ObjectProvider<AgentPlatform> platform;

    public EmbabelPlanning(ObjectProvider<AgentPlatform> platform) {
        this.platform = Objects.requireNonNull(platform, "platform");
    }

    @Override
    public List<Services.Spec> plan(Inquiry inquiry, List<Services.Spec> available, Set<String> fresh) {
        AgentPlatform current = platform.getIfAvailable();
        if (current != null) {
            List<String> actions = HallBridge.actionNames(current);
            LOG.info("inquiry {}: the planner knows {} actions right now: {}", inquiry.inquiryId(), actions.size(),
                    actions);
        }
        return rule.plan(inquiry, available, fresh);
    }
}
