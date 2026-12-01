package ai.badmonkey.agentspaces.superfriends.gpt;

import ai.badmonkey.agentspaces.agent.AgentSpaces;
import ai.badmonkey.agentspaces.capabilities.orderedlog.OrderedTakes;
import ai.badmonkey.agentspaces.identity.PeerIdentity;
import ai.badmonkey.agentspaces.superfriends.common.Rendezvous;
import ai.badmonkey.agentspaces.superfriends.wire.Hall;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.stereotype.Component;

import java.time.Duration;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicReference;

/**
 * Forms the orders desk after the application is up (CONTRACT.md section 9): the volunteer bean
 * is already bound, so on a background thread this waits for the other volunteers' cards,
 * registers the Raft coordinator over the three desk peers, and only then binds the
 * {@link Executor} through the facade. When the volunteers do not all appear within
 * {@code superfriends.desk.timeout} the peer carries on without an executor.
 */
@Component
public class Desk implements ApplicationRunner {

    private static final Logger log = LoggerFactory.getLogger(Desk.class);

    private final AgentSpaces spaces;
    private final PeerIdentity identity;
    private final Duration timeout;
    private final AtomicReference<OrderedTakes> ordered = new AtomicReference<>();
    private volatile boolean formed;

    public Desk(AgentSpaces spaces, PeerIdentity identity,
                @Value("${superfriends.desk.timeout:90s}") Duration timeout) {
        this.spaces = spaces;
        this.identity = identity;
        this.timeout = timeout;
    }

    @Override
    public void run(ApplicationArguments args) {
        Thread thread = new Thread(this::form, "superfriends-desk");
        thread.setDaemon(true);
        thread.start();
    }

    private void form() {
        AgentSpaces.GroupContext group = spaces.group(Hall.GROUP);
        // Rendezvous.formDesk holds the log under the space's registered writer ("<peer>/app" on a
        // Spring peer) and falls back to the executor's name only on a plain-Java peer.
        log.info("desk: waiting up to {} for the volunteers {}", timeout, Hall.DESKS);
        try {
            OrderedTakes takes = Rendezvous.formDesk(group, identity, Executor.NAME, Hall.DESKS, timeout);
            ordered.set(takes);
            group.bind(new Executor(takes, GptConfig.PEER));
            formed = true;
            log.info("desk: formed over {} and bound {}", Hall.DESKS, Executor.NAME);
        } catch (IllegalStateException e) {
            log.warn("desk: not formed, running without an executor ({})", e.getMessage());
        } catch (RuntimeException e) {
            log.warn("desk: could not form the orders desk, running without an executor", e);
        }
    }

    /** Whether the executor is bound. */
    public boolean formed() {
        return formed;
    }

    public Optional<OrderedTakes> ordered() {
        return Optional.ofNullable(ordered.get());
    }
}
