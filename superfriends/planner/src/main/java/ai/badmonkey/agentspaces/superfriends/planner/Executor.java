package ai.badmonkey.agentspaces.superfriends.planner;

import ai.badmonkey.agentspaces.agent.Tagged;
import ai.badmonkey.agentspaces.agent.annotation.AgentSpec;
import ai.badmonkey.agentspaces.agent.annotation.OrderedTake;
import ai.badmonkey.agentspaces.capabilities.orderedlog.OrderedTakes;
import ai.badmonkey.agentspaces.superfriends.common.DeskLog;
import ai.badmonkey.agentspaces.superfriends.common.Fixtures;
import ai.badmonkey.agentspaces.superfriends.common.Tags;
import ai.badmonkey.agentspaces.superfriends.wire.Fill;
import ai.badmonkey.agentspaces.superfriends.wire.Hall;
import ai.badmonkey.agentspaces.superfriends.wire.TradeOrder;

import java.time.Instant;
import java.util.Objects;

/**
 * The desk's executor (CONTRACT.md section 9): takes trade orders through the ordered log, so the
 * three desk peers race and exactly one fills each order. Not a Spring bean: {@link DeskRunner} binds
 * it through the facade once the coordinator is registered.
 */
@AgentSpec(name = Executor.NAME, description = "Executes paper-trade orders exactly once on the desk",
        goals = {"execute orders"})
public final class Executor {

    public static final String NAME = "executor-planner";

    private final OrderedTakes ordered;

    private final DeskLog deskLog;

    public Executor(OrderedTakes ordered) {
        this.ordered = Objects.requireNonNull(ordered, "ordered");
        // The log index on a fill comes from this peer's log having applied the claim (DeskLog).
        this.deskLog = new DeskLog(this.ordered);
    }

    @OrderedTake(space = Hall.ORDERS, lease = "30s", pollTimeout = "2s", resultLease = "1h",
            description = "Fills a trade order against the paper book")
    public Tagged<Fill> execute(TradeOrder order) {
        double price = Fixtures.of(order.ticker()).lastPrice();
        Fill fill = new Fill(order.inquiryId(), order.ticker(), order.side(), order.quantity(), price,
                HallConfiguration.PEER, deskLog.indexOfCurrentTake(), Instant.now());
        return Tagged.of(fill, Tags.of(order.inquiryId(), order.ticker(), NAME));
    }
}
