package ai.badmonkey.agentspaces.superfriends.common;

import ai.badmonkey.agentspaces.agent.TakeContext;
import ai.badmonkey.agentspaces.api.entry.EntryId;
import ai.badmonkey.agentspaces.capabilities.orderedlog.OrderedTakes;

import java.time.Duration;
import java.util.Map;
import java.util.Objects;
import java.util.concurrent.ConcurrentHashMap;

/**
 * The log index a desk executor stamps on its {@code Fill}: an index of this peer's own copy of the
 * orders log at which the executor's claim on the order has been applied.
 *
 * <p>Reading {@code raft().commitIndex()} inside the executor is not enough. The coordinator adopts
 * a take as soon as the committed claim shows in the space, and the space can carry that claim
 * here from the leader before the leader's next append tells this follower the new commit index.
 * The executor then ran with the follower still at the index before the claim, 0 for the first
 * order, so a fill carried a log index that did not cover its own claim. This class hears each
 * claim of this holder as this peer's log applies it, and the executor waits for that.
 */
public final class DeskLog {

    /** Long enough for several leader appends; the follower hears the commit within one of them. */
    private static final Duration APPLY_WAIT = Duration.ofSeconds(10);

    private final OrderedTakes ordered;
    private final Map<EntryId, Long> appliedAt = new ConcurrentHashMap<>();

    /**
     * Starts listening to the coordinator's committed claims. Build it before the executor is bound,
     * so no claim of the executor is applied unheard.
     *
     * @param ordered the desk's coordinator
     */
    public DeskLog(OrderedTakes ordered) {
        this.ordered = Objects.requireNonNull(ordered, "ordered");
        ordered.onCommitted((entryId, claim) -> {
            // Only this holder's claims: the listener hears every desk's claims, and the others'
            // would never be read back here.
            if (claim.holder().equals(ordered.holder())) {
                appliedAt.put(entryId, ordered.raft().commitIndex());
            }
        });
    }

    /**
     * The log index for the order the calling {@code @OrderedTake} method is filling: the commit
     * index this peer's log had when it applied the claim, so at or after the claim's own index.
     * Waits for this peer's log to apply the claim when the space delivered it first. Outside a
     * take, or if the log has not applied the claim within the wait, it answers the current commit
     * index: the order was still taken exactly once, and the fill is worth more than the stamp.
     *
     * @return the log index to stamp
     */
    public long indexOfCurrentTake() {
        EntryId entryId = TakeContext.current().map(context -> context.taken().entryId()).orElse(null);
        if (entryId == null) {
            return ordered.raft().commitIndex();
        }
        Await.until(APPLY_WAIT, () -> appliedAt.containsKey(entryId));
        Long index = appliedAt.remove(entryId);
        return index == null ? ordered.raft().commitIndex() : index;
    }
}
