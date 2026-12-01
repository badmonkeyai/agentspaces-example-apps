package ai.badmonkey.agentspaces.superfriends.planner;

import ai.badmonkey.agentspaces.agent.AgentSpaces;
import ai.badmonkey.agentspaces.capabilities.orderedlog.OrderedTakes;
import ai.badmonkey.agentspaces.identity.PeerIdentity;
import ai.badmonkey.agentspaces.superfriends.common.Rendezvous;
import ai.badmonkey.agentspaces.superfriends.wire.Hall;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.stereotype.Component;

import java.util.Objects;

/**
 * Forms the desk (CONTRACT.md section 9) on a background thread once the application is up: wait
 * for the three volunteers' cards, register the Raft coordinator over {@code orders}, then bind the
 * {@link Executor}. The volunteer bean is bound before this runs (the bean post-processor binds it
 * at creation), so the order is: volunteer, desk, executor. On timeout the planner runs without a
 * desk and says so.
 */
@Component
public class DeskRunner implements ApplicationRunner {

    private static final Logger LOG = LoggerFactory.getLogger(DeskRunner.class);

    private final AgentSpaces.GroupContext group;
    private final PeerIdentity identity;
    private final PlannerProperties properties;
    private volatile OrderedTakes ordered;

    public DeskRunner(AgentSpaces.GroupContext group, PeerIdentity identity, PlannerProperties properties) {
        this.group = Objects.requireNonNull(group, "group");
        this.identity = Objects.requireNonNull(identity, "identity");
        this.properties = Objects.requireNonNull(properties, "properties");
    }

    @Override
    public void run(ApplicationArguments args) {
        Thread thread = new Thread(this::formDesk, "superfriends-desk");
        thread.setDaemon(true);
        thread.start();
    }

    void formDesk() {
        try {
            OrderedTakes takes = Rendezvous.formDesk(group, identity, Executor.NAME, Hall.DESKS,
                    properties.desk().timeout());
            group.bind(new Executor(takes));
            ordered = takes;
            LOG.info("desk formed over {}; executor bound", Hall.DESKS);
        } catch (IllegalStateException e) {
            LOG.warn("no desk: {}; the planner runs without an executor", e.getMessage());
        } catch (RuntimeException e) {
            LOG.warn("desk formation failed; the planner runs without an executor", e);
        }
    }

    /** The coordinator, once the desk has formed. */
    public OrderedTakes ordered() {
        return ordered;
    }
}
