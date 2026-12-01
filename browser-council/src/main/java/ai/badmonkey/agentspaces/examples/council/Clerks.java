/*
 * Copyright 2026 Bad Monkey, Inc.
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *     http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */
package ai.badmonkey.agentspaces.examples.council;

import ai.badmonkey.agentspaces.agent.AgentBinder;
import ai.badmonkey.agentspaces.agent.AgentIdentityFactory;
import ai.badmonkey.agentspaces.agent.AgentSpaces;
import ai.badmonkey.agentspaces.agent.annotation.AgentSpec;
import ai.badmonkey.agentspaces.agent.annotation.OrderedTake;
import ai.badmonkey.agentspaces.api.spi.AgentIdentity;
import ai.badmonkey.agentspaces.capabilities.orderedlog.FileLogStore;
import ai.badmonkey.agentspaces.capabilities.orderedlog.OrderedTakes;
import ai.badmonkey.agentspaces.common.codec.CborCodec;
import ai.badmonkey.agentspaces.common.id.PeerId;
import ai.badmonkey.agentspaces.examples.council.Council.Minute;
import ai.badmonkey.agentspaces.examples.council.Council.Verdict;
import ai.badmonkey.agentspaces.identity.PeerIdentity;
import ai.badmonkey.agentspaces.space.replicated.ReplicatedSpace;
import ai.badmonkey.agentspaces.space.replicated.TakeClaim;
import org.springframework.context.ConfigurableApplicationContext;

import java.nio.file.Path;
import java.time.InstantSource;
import java.util.List;
import java.util.Objects;
import java.util.Random;
import java.util.concurrent.CopyOnWriteArrayList;

/**
 * The clerks' desk: an ordered log over the {@code decisions} space with three voters, the two
 * Java clerks and the Node clerk ({@code agentspaces-node run clerk.yaml}), and a {@link Clerk}
 * on each Java member. A {@link Verdict} the Speaker gavels is taken through the log's commit
 * order, so every voter decides the same take and exactly one clerk minutes it, fleet-wide,
 * whichever clerk leads and whichever dies.
 */
public final class Clerks {

    private Clerks() {
    }

    /** The clerk's agent name; the coordinator takes under the same identity. */
    public static final String CLERK = "clerk";

    /** The clerk: minutes each verdict once. */
    @AgentSpec(name = CLERK, description = "Minutes each decision of the committee exactly once",
            goals = {"keep the minutes"})
    public static final class Clerk {
        private final String name;
        private final OrderedTakes desk;

        public Clerk(String name, OrderedTakes desk) {
            this.name = Objects.requireNonNull(name, "name");
            this.desk = Objects.requireNonNull(desk, "desk");
        }

        @OrderedTake(space = Council.DECISIONS, lease = "30s", pollTimeout = "1s",
                resultSpace = Council.MINUTES, resultLease = "24h")
        public Minute minute(Verdict verdict) {
            return new Minute(verdict.motionId(), verdict.title(), verdict.winner(), verdict.tally(), name,
                    desk.raft().commitIndex());
        }
    }

    /** One Java seat of the desk: the peer's name, its coordinator, its bound clerk, and the claims its log committed. */
    public record Seat(String name, OrderedTakes desk, AgentBinder.Bound clerk, List<TakeClaim> committed) {
    }

    /**
     * Seats one Java clerk: registers the coordinator for the decisions space with the fixed
     * member list (the two Java clerks and the Node clerk), its Raft state durable under
     * {@code logDir}, taking under the clerk's own attested identity, and binds the clerk, which
     * is what lets {@code @OrderedTake} bind on that peer. The election seed is chosen so the
     * first timeout is the longest the log allows: the Node clerk, started earlier and already
     * canvassing, wins the first election, and the test knows whom to kill.
     *
     * @param context the peer's application context
     * @param members every voter's PeerId, the same list on every member
     * @param logDir  where this member's Raft term, vote, and entries are kept
     * @param seed    the election-timer seed; see {@link #slowSeed}
     * @return the seat
     */
    public static Seat seat(ConfigurableApplicationContext context, List<PeerId> members, Path logDir, long seed) {
        AgentSpaces.GroupContext group = context.getBean(AgentSpaces.class).group(Council.GROUP);
        PeerIdentity identity = context.getBean(PeerIdentity.class);
        String name = context.getEnvironment().getProperty("council.peer-name", "clerk");
        ReplicatedSpace decisions = (ReplicatedSpace) group.space(Council.DECISIONS);
        AgentIdentity clerk = context.getBean(AgentIdentityFactory.class).identityFor(CLERK);
        OrderedTakes desk = OrderedTakes.over(group.pipes(), CborCodec.defaultCodec(), identity, clerk, members,
                InstantSource.system(), seed, decisions, new FileLogStore(logDir));
        List<TakeClaim> committed = new CopyOnWriteArrayList<>();
        desk.onCommitted((entryId, claim) -> committed.add(claim));
        group.ordered(Council.DECISIONS, desk);
        return new Seat(name, desk, group.bind(new Clerk(name, desk)), committed);
    }

    /**
     * A seed whose first election timeout is the longest the log draws (the log draws
     * {@code 5 + nextInt(5)} ticks), so a member seated with it follows rather than leads at
     * first; distinct per member so later timeouts differ.
     */
    public static long slowSeed(long from) {
        for (long seed = from; ; seed++) {
            if (new Random(seed).nextInt(5) == 4) {
                return seed;
            }
        }
    }
}
