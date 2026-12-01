package ai.badmonkey.agentspaces.superfriends.claude;

import ai.badmonkey.agentspaces.agent.AgentBinder;
import ai.badmonkey.agentspaces.agent.Tagged;
import ai.badmonkey.agentspaces.agent.annotation.AgentSpec;
import ai.badmonkey.agentspaces.agent.annotation.OrderedTake;
import ai.badmonkey.agentspaces.agent.annotation.SpaceNotify;
import ai.badmonkey.agentspaces.capabilities.orderedlog.OrderedTakes;
import ai.badmonkey.agentspaces.micronaut.FleetContext;
import ai.badmonkey.agentspaces.micronaut.SpaceAgent;
import ai.badmonkey.agentspaces.superfriends.common.DeskLog;
import ai.badmonkey.agentspaces.superfriends.common.Fixtures;
import ai.badmonkey.agentspaces.superfriends.common.Rendezvous;
import ai.badmonkey.agentspaces.superfriends.common.Tags;
import ai.badmonkey.agentspaces.superfriends.wire.Fill;
import ai.badmonkey.agentspaces.superfriends.wire.Hall;
import ai.badmonkey.agentspaces.superfriends.wire.TradeOrder;
import io.micronaut.context.annotation.Property;
import io.micronaut.context.annotation.Requires;
import io.micronaut.context.event.StartupEvent;
import io.micronaut.runtime.event.annotation.EventListener;
import jakarta.annotation.PreDestroy;
import jakarta.inject.Singleton;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.time.Duration;
import java.time.Instant;
import java.util.Objects;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicReference;

/**
 * This peer's seat on the orders desk (CONTRACT.md section 9). The orders space is ORDERED across
 * planner, gpt and claude with no configured member list: the bean-bound {@link Volunteer}
 * ({@code desk-claude}) publishes the card the other desks wait for; on startup a background
 * thread waits for all three volunteers ({@code Rendezvous.formDesk}), registers the Raft-backed
 * coordinator, and only then binds the {@link Executor} through the facade's {@code group.bind},
 * because the coordinator must be registered before an {@code @OrderedTake} binding. A timeout
 * (no other desk around, as in this module's own test) is logged and the peer carries on without
 * an executor.
 */
public final class Desk {

    private Desk() {
    }

    /** The harmless volunteer: a card named {@code desk-claude} and a log line per fill. */
    @SpaceAgent(name = Hall.DESK_CLAUDE, description = "Volunteers claude for the orders desk and logs fills", goals = {"desk"})
    public static class Volunteer {

        private static final Logger LOG = LoggerFactory.getLogger(Volunteer.class);

        @SpaceNotify(space = Hall.ORDERS, description = "Logs every fill on the paper book")
        public void onFill(Fill fill) {
            LOG.info("fill: {} {} x{} at {} by {} (log index {})", fill.side(), fill.ticker(), fill.quantity(),
                    fill.price(), fill.filledBy(), fill.logIndex());
        }
    }

    /** The executor: bound by {@link Former} after the desk has formed, never as a framework bean. */
    @AgentSpec(name = Former.EXECUTOR, description = "Executes paper-trade orders exactly once on the orders log", goals = {"execute"})
    public static final class Executor {

        private final OrderedTakes ordered;

        private final DeskLog deskLog;

        public Executor(OrderedTakes ordered) {
            this.ordered = Objects.requireNonNull(ordered, "ordered");
            // The log index on a fill comes from this peer's log having applied the claim (DeskLog).
            this.deskLog = new DeskLog(this.ordered);
        }

        @OrderedTake(space = Hall.ORDERS, lease = "30s", pollTimeout = "2s", resultLease = "1h",
                     description = "Fills a trade order against the paper book at the fixture's last price")
        public Tagged<Fill> execute(TradeOrder order) {
            double price = Fixtures.of(order.ticker()).lastPrice();
            Fill fill = new Fill(order.inquiryId(), order.ticker(), order.side(), order.quantity(), price, Librarian.PEER,
                    deskLog.indexOfCurrentTake(), Instant.now());
            return Tagged.of(fill, Tags.of(order.inquiryId(), order.ticker(), Former.EXECUTOR));
        }
    }

    /** Forms the desk on a background thread after startup and binds the executor. */
    @Singleton
    @Requires(property = "agentspaces.enabled", notEquals = "false")
    public static class Former {

        public static final String EXECUTOR = "executor-claude";
        private static final Logger LOG = LoggerFactory.getLogger(Former.class);

        private final FleetContext fleet;
        private final Duration timeout;
        private final AtomicReference<OrderedTakes> ordered = new AtomicReference<>();
        private final AtomicReference<AgentBinder.Bound> executor = new AtomicReference<>();
        private volatile Thread thread;
        private volatile boolean timedOut;

        public Former(FleetContext fleet, @Property(name = "superfriends.desk.timeout", defaultValue = "90s") Duration timeout) {
            this.fleet = fleet;
            this.timeout = timeout;
        }

        @EventListener
        public void onStartup(StartupEvent event) {
            Thread t = new Thread(this::form, "superfriends-claude-desk");
            t.setDaemon(true);
            thread = t;
            t.start();
        }

        void form() {
            try {
                OrderedTakes takes = Rendezvous.formDesk(fleet.group(), fleet.identity(), EXECUTOR, Hall.DESKS, timeout);
                ordered.set(takes);
                executor.set(fleet.group().bind(new Executor(takes)));
                LOG.info("desk formed; {} bound on the orders log", EXECUTOR);
            } catch (IllegalStateException e) {
                timedOut = true;
                LOG.warn("desk not formed within {}: {}; continuing without an executor", timeout, e.getMessage());
            } catch (RuntimeException e) {
                LOG.warn("desk formation failed; continuing without an executor", e);
            }
        }

        public Optional<OrderedTakes> ordered() {
            return Optional.ofNullable(ordered.get());
        }

        public boolean executorBound() {
            return executor.get() != null;
        }

        public boolean timedOut() {
            return timedOut;
        }

        @PreDestroy
        public void stop() {
            Thread t = thread;
            if (t != null) {
                t.interrupt();
            }
            AgentBinder.Bound bound = executor.getAndSet(null);
            if (bound != null) {
                try {
                    bound.close();
                } catch (Exception e) {
                    LOG.debug("closing the executor binding", e);
                }
            }
        }
    }
}
