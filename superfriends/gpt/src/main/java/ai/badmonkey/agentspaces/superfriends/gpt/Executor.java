package ai.badmonkey.agentspaces.superfriends.gpt;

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
 * The paper-trade executor: races the other desks' executors on the ordered log, and the log
 * commits exactly one take per order. Bound through the facade after the desk is formed, never
 * as a framework bean, because the coordinator must exist before the binding.
 */
@AgentSpec(name = Executor.NAME, description = "Executes a trade order against the paper book, exactly once")
public class Executor {

    public static final String NAME = "executor-" + GptConfig.PEER;

    private final OrderedTakes ordered;

    private final DeskLog deskLog;
    private final String peer;

    public Executor(OrderedTakes ordered, String peer) {
        this.ordered = Objects.requireNonNull(ordered, "ordered");
        // The log index on a fill comes from this peer's log having applied the claim (DeskLog).
        this.deskLog = new DeskLog(this.ordered);
        this.peer = Objects.requireNonNull(peer, "peer");
    }

    @OrderedTake(space = Hall.ORDERS, lease = "30s", pollTimeout = "2s", resultLease = "1h",
            description = "Fills a trade order at the last fixture price")
    public Tagged<Fill> execute(TradeOrder order) {
        double price = Fixtures.of(order.ticker()).lastPrice();
        Fill fill = new Fill(order.inquiryId(), order.ticker(), order.side(), order.quantity(), price, peer,
                deskLog.indexOfCurrentTake(), Instant.now());
        return Tagged.of(fill, Tags.of(order.inquiryId(), order.ticker(), NAME));
    }
}
