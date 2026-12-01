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
package ai.badmonkey.agentspaces.examples.jev;

import ai.badmonkey.agentspaces.agent.AgentBinder;
import ai.badmonkey.agentspaces.agent.AgentIdentityFactory;
import ai.badmonkey.agentspaces.agent.AgentSpaces;
import ai.badmonkey.agentspaces.agent.annotation.AgentSpec;
import ai.badmonkey.agentspaces.agent.annotation.OrderedTake;
import ai.badmonkey.agentspaces.capabilities.orderedlog.OrderedTakes;
import ai.badmonkey.agentspaces.api.spi.AgentIdentity;
import ai.badmonkey.agentspaces.common.codec.CborCodec;
import ai.badmonkey.agentspaces.common.id.PeerId;
import ai.badmonkey.agentspaces.examples.jev.Support.BillingCase;
import ai.badmonkey.agentspaces.examples.jev.Support.BillingReceipt;
import ai.badmonkey.agentspaces.identity.PeerIdentity;
import ai.badmonkey.agentspaces.space.replicated.ReplicatedSpace;
import org.springframework.context.ConfigurableApplicationContext;

import java.time.InstantSource;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

/**
 * The billing desk: an ordered log over the billing space and a clerk on each member. A
 * {@link BillingCase} the judge routed to billing is taken through the log's commit order,
 * so every member decides the same take and exactly one clerk completes it, fleet-wide.
 * Two clerks race for every case; the receipt names the one the log committed. Raft commits on
 * a majority of its members, so a desk of two commits only while both billing peers are up. A
 * third clerk, a third billing peer in the member list, would let one of the three die; this
 * example keeps two.
 */
public final class Billing {

    private Billing() {
    }

    /** The clerk's agent name; the coordinator takes under the same identity. */
    public static final String CLERK = "billing-clerk";

    /** The clerk: completes each billing case once. */
    @AgentSpec(name = CLERK, description = "Opens the refund review for a billing ticket, exactly once",
            goals = {"settle billing cases"})
    public static final class Clerk {
        private final String name;
        private final OrderedTakes desk;

        public Clerk(String name, OrderedTakes desk) {
            this.name = Objects.requireNonNull(name, "name");
            this.desk = Objects.requireNonNull(desk, "desk");
        }

        @OrderedTake(space = Support.BILLING, lease = "30s", pollTimeout = "1s",
                resultSpace = Support.VERDICTS, resultLease = "24h")
        public BillingReceipt settle(BillingCase billingCase) {
            return new BillingReceipt(billingCase.ticketId(), "refund review opened for " + billingCase.customer(),
                    name, desk.raft().commitIndex());
        }
    }

    /** One seat of the desk: the peer's name, its coordinator, and its bound clerk. */
    public record Seat(String name, OrderedTakes desk, AgentBinder.Bound clerk) {
    }

    /**
     * Forms the desk over the billing peers. The starter cannot infer an ordered log's
     * member set, so this runs once all the billing peers are up: each registers the
     * coordinator for the billing space with the same fixed member list, taking under the
     * clerk's own attested identity, and then binds its clerk, which is what lets
     * {@code @OrderedTake} bind on that peer.
     *
     * @param billingPeers the billing peers' application contexts, in a stable order
     * @return the seats, one per peer
     */
    public static List<Seat> formDesk(List<ConfigurableApplicationContext> billingPeers) {
        List<PeerId> members = billingPeers.stream()
                .map(context -> context.getBean(PeerIdentity.class).peerId()).toList();
        List<Seat> seats = new ArrayList<>();
        long seed = 4100L;
        for (ConfigurableApplicationContext context : billingPeers) {
            AgentSpaces.GroupContext group = context.getBean(AgentSpaces.class).group(Support.GROUP);
            PeerIdentity identity = context.getBean(PeerIdentity.class);
            String name = context.getEnvironment().getProperty("example.peer-name", "billing");
            ReplicatedSpace billing = (ReplicatedSpace) group.space(Support.BILLING);
            AgentIdentity clerk = context.getBean(AgentIdentityFactory.class).identityFor(CLERK);
            OrderedTakes desk = OrderedTakes.over(group.pipes(), CborCodec.defaultCodec(), identity, clerk, members,
                    InstantSource.system(), seed++, billing);
            group.ordered(Support.BILLING, desk);
            seats.add(new Seat(name, desk, group.bind(new Clerk(name, desk))));
        }
        return seats;
    }
}
