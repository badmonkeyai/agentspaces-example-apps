package ai.badmonkey.agentspaces.superfriends.common;

import ai.badmonkey.agentspaces.agent.AgentSpaces;
import ai.badmonkey.agentspaces.api.ad.AgentCard;
import ai.badmonkey.agentspaces.capabilities.orderedlog.OrderedTakes;
import ai.badmonkey.agentspaces.common.codec.CborCodec;
import ai.badmonkey.agentspaces.common.id.AgentId;
import ai.badmonkey.agentspaces.common.id.PeerId;
import ai.badmonkey.agentspaces.identity.PeerIdentity;
import ai.badmonkey.agentspaces.space.replicated.ReplicatedSpace;
import ai.badmonkey.agentspaces.superfriends.wire.Hall;

import java.time.Duration;
import java.time.InstantSource;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Objects;
import java.util.Set;
import java.util.TreeSet;

/**
 * Forms the ordered-log quorum for the orders space across processes with no configured member
 * list. Each desk peer first binds a trivial "desk volunteer" agent (one of {@link Hall#DESKS}),
 * then calls {@link #formDesk}: it waits until every volunteer's card is visible, takes the cards'
 * issuer peer ids in sorted order (the same list on every peer), builds the Raft-backed
 * {@link OrderedTakes} over them and registers it as the coordinator of the orders space, after
 * which an {@code @OrderedTake} agent may be bound on this peer.
 *
 * <p>A quorum among volunteers, as the ordered-log capability describes it. The order of
 * operations matters: bind the volunteer, form the desk, then bind the executor.
 */
public final class Rendezvous {

    private Rendezvous() {
    }

    /** The peer ids of the volunteers whose cards are visible now, sorted. */
    public static Set<PeerId> visibleVolunteers(AgentSpaces.GroupContext group, List<String> volunteers) {
        Set<String> names = new HashSet<>(volunteers);
        Set<PeerId> peers = new TreeSet<>(Comparator.comparing(PeerId::value));
        for (AgentCard card : group.discovery().find(AgentCard.class, c -> names.contains(c.agent().localName()))) {
            peers.add(card.issuer());
        }
        return peers;
    }

    /**
     * Waits for the volunteers and registers the coordinator. Returns the ordered-takes handle so the
     * executor can read the Raft log's commit index. {@code executorName} is the holder name only when
     * the orders space has no registered writer (the plain runtime); otherwise the writer's name is used.
     *
     * @throws IllegalStateException when the volunteers do not all appear within the timeout
     */
    public static OrderedTakes formDesk(AgentSpaces.GroupContext group, PeerIdentity identity, String executorName,
                                        List<String> volunteers, Duration timeout) {
        Objects.requireNonNull(group, "group");
        boolean complete = Await.until(timeout, () -> visibleVolunteers(group, volunteers).size() >= volunteers.size());
        Set<PeerId> peers = visibleVolunteers(group, volunteers);
        if (!complete) {
            throw new IllegalStateException("only " + peers.size() + " of " + volunteers.size()
                    + " desk volunteers appeared within " + timeout + ": " + peers);
        }
        List<PeerId> members = List.copyOf(peers);
        long seed = identity.peerId().value().hashCode();
        ReplicatedSpace orders = (ReplicatedSpace) group.space(Hall.ORDERS);
        // The binder refuses an @OrderedTake whose coordinator holds takes under a name other than the
        // space's registered writer (the Spring and Micronaut starters register every space as
        // "<peer>/app"), so the holder is the writer's local name when the space has one.
        String holder = group.writer(Hall.ORDERS).map(AgentId::localName).orElse(executorName);
        OrderedTakes ordered = OrderedTakes.over(group.pipes(), CborCodec.defaultCodec(), identity, holder,
                members, InstantSource.system(), seed, orders);
        group.ordered(Hall.ORDERS, ordered);
        return ordered;
    }
}
