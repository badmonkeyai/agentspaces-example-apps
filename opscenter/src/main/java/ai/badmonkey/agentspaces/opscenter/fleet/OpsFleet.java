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
package ai.badmonkey.agentspaces.opscenter.fleet;

import ai.badmonkey.agentspaces.agent.AgentBinder;
import ai.badmonkey.agentspaces.agent.AgentSpaces;
import ai.badmonkey.agentspaces.api.ad.GroupAdvertisement;
import ai.badmonkey.agentspaces.api.ad.PeerAdvertisement;
import ai.badmonkey.agentspaces.api.space.ConflictStrategyType;
import ai.badmonkey.agentspaces.capabilities.orderedlog.OrderedTakes;
import ai.badmonkey.agentspaces.capabilities.orderedlog.RaftLog;
import ai.badmonkey.agentspaces.capabilities.runtime.CapabilityRuntime;
import ai.badmonkey.agentspaces.capabilities.vote.VoteCapability;
import ai.badmonkey.agentspaces.common.codec.CborCodec;
import ai.badmonkey.agentspaces.common.id.GroupId;
import ai.badmonkey.agentspaces.common.id.PeerId;
import ai.badmonkey.agentspaces.discovery.AdCache;
import ai.badmonkey.agentspaces.discovery.DiscoveryService;
import ai.badmonkey.agentspaces.identity.PeerIdentity;
import ai.badmonkey.agentspaces.peering.membership.GroupMembership;
import ai.badmonkey.agentspaces.peering.node.GroupRuntime;
import ai.badmonkey.agentspaces.peering.node.PeerNode;
import ai.badmonkey.agentspaces.peering.transport.TcpTransport;
import ai.badmonkey.agentspaces.space.replicated.ReplicatedSpace;

import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.Instant;
import java.time.InstantSource;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * The fabric under the operations center: one peer group, six spaces, a vote capability
 * on every peer, and a Raft-ordered take coordinator on the executor peers. Each peer is
 * built the way the numbered examples build theirs, through the {@link AgentSpaces}
 * facade, so {@code @Ballot}, {@code @OnDecision} and {@code @OrderedTake} bind.
 *
 * <p>Everything runs in one JVM over loopback TCP so the demo is one command, and every
 * peer is a separate {@link PeerNode} with its own identity, so closing one is the same
 * event the fleet sees when a process dies.
 */
public final class OpsFleet {

    public static final String GROUP = "opscenter";
    public static final String FOUNDING = "opscenter-v1";
    public static final String HOST = "127.0.0.1";

    /** Incidents land here and are taken under lease (LEASE_RACE). */
    public static final String INCIDENTS = "incidents";
    /** Everything learned, decided, approved and executed about an incident. */
    public static final String EVIDENCE = "evidence";
    /** The risk panel's proposals and signed ballots. */
    public static final String REVIEWS = "reviews";
    /** Remediation orders, taken exactly once through the ordered log. */
    public static final String ACTIONS = "actions";
    /**
     * Where the console writes a {@code Directive} (PAUSE, RESUME, DRAIN) when an operator uses its "Broadcast
     * directive" form. The console shows that form whenever command-and-control is on, and the commander
     * answers "no control space" without this space, so the space stays. No agent in this app attaches a
     * {@code DirectiveGate}, so a directive is written and audited and nothing honors it; a fleet that wants
     * pause and drain from the console attaches a gate to each worker.
     */
    public static final String CONTROL = "fleet-control";
    /** The console's audit trail: one record for every command an operator runs. */
    public static final String AUDIT = "c2-audit";

    public static final List<String> SPACES = List.of(INCIDENTS, EVIDENCE, REVIEWS, ACTIONS, CONTROL, AUDIT);
    public static final Duration TICK = Duration.ofMillis(250);

    private OpsFleet() {
    }

    public static GroupAdvertisement group() {
        GroupId groupId = GroupId.fromFounding(FOUNDING.getBytes(StandardCharsets.UTF_8));
        return new GroupAdvertisement("aspace://" + groupId.value(), PeerIdentity.generate().peerId(), groupId,
                Instant.EPOCH, Duration.ofDays(365), GROUP, GroupAdvertisement.MembershipPolicy.OPEN,
                ConflictStrategyType.LEASE_RACE, GroupAdvertisement.GossipParameters.defaults());
    }

    /** One member of the fleet: a node, its replicas of every space, and its bound agents. */
    public static final class Peer implements AutoCloseable {

        private final String name;
        private final PeerIdentity identity;
        private final PeerNode node;
        private final GroupRuntime runtime;
        private final DiscoveryService discovery;
        private final Map<String, ReplicatedSpace> spaces;
        private final AgentSpaces facade;
        private final AgentSpaces.GroupContext group;
        private final VoteCapability vote;
        private final CborCodec codec;
        private final int port;
        private final List<AutoCloseable> agents = new ArrayList<>();

        Peer(String name, PeerIdentity identity, PeerNode node, GroupRuntime runtime, DiscoveryService discovery,
             Map<String, ReplicatedSpace> spaces, AgentSpaces facade, AgentSpaces.GroupContext group,
             VoteCapability vote, CborCodec codec, int port) {
            this.name = name;
            this.identity = identity;
            this.node = node;
            this.runtime = runtime;
            this.discovery = discovery;
            this.spaces = spaces;
            this.facade = facade;
            this.group = group;
            this.vote = vote;
            this.codec = codec;
            this.port = port;
        }

        public String name() {
            return name;
        }

        public PeerIdentity identity() {
            return identity;
        }

        public PeerId peerId() {
            return identity.peerId();
        }

        public PeerNode node() {
            return node;
        }

        public GroupRuntime runtime() {
            return runtime;
        }

        public DiscoveryService discovery() {
            return discovery;
        }

        public ReplicatedSpace space(String spaceName) {
            return spaces.get(spaceName);
        }

        public Map<String, ReplicatedSpace> spaces() {
            return spaces;
        }

        public AgentSpaces.GroupContext group() {
            return group;
        }

        public VoteCapability vote() {
            return vote;
        }

        public CborCodec codec() {
            return codec;
        }

        public int port() {
            return port;
        }

        /** Binds an annotated agent into the group; its card goes out to the fleet. */
        public AgentBinder.Bound bind(Object agent) {
            AgentBinder.Bound bound = group.bind(agent);
            agents.add(bound);
            return bound;
        }

        /** Keeps a non-annotated component alive for the peer's lifetime, and closes it with the peer. */
        public <T extends AutoCloseable> T run(T component) {
            agents.add(component);
            return component;
        }

        /** Closing a peer is the fleet's view of {@code kill -9}: nothing it held gets renewed. */
        @Override
        public void close() {
            for (AutoCloseable agent : agents) {
                quietly(agent);
            }
            quietly(facade);
            spaces.values().forEach(OpsFleet::quietly);
            quietly(node);
        }
    }

    /**
     * Starts one peer. The first peer passes {@code seedPort == 0}; every later peer seeds from
     * the first. Every peer registers every space and provides a vote capability on the
     * reviews space, because a ballot's voter is the peer's own agent and ballots that name
     * anyone else are refused as forged.
     */
    public static Peer startPeer(String name, int port, int seedPort) throws Exception {
        PeerIdentity identity = PeerIdentity.generate();
        PeerNode node = PeerNode.builder(identity).build();
        node.listen(new TcpTransport(), HOST + ":" + port);
        List<PeerAdvertisement.Endpoint> seeds = seedPort == 0 ? List.of()
                : List.of(new PeerAdvertisement.Endpoint("tcp", HOST + ":" + seedPort, 0));
        GroupRuntime runtime = node.joinGroup(group(),
                new GroupMembership.Config(Duration.ofSeconds(30), Duration.ofSeconds(2), 2), seeds);
        CborCodec codec = CborCodec.defaultCodec();
        InstantSource clock = InstantSource.system();
        DiscoveryService discovery = new DiscoveryService(runtime, new AdCache(codec, clock), codec,
                identity.peerId());

        Map<String, ReplicatedSpace> spaces = new LinkedHashMap<>();
        for (String spaceName : SPACES) {
            spaces.put(spaceName, ReplicatedSpace.builder(runtime, spaceName, identity, name)
                    .settleWindow(Duration.ofMillis(200))
                    .build());
        }

        AgentSpaces facade = new AgentSpaces(identity, clock);
        AgentSpaces.GroupContext group = facade.register(GROUP, runtime.id(), runtime, discovery)
                .capabilities(new CapabilityRuntime(runtime, discovery, identity));
        spaces.forEach(group::space);

        VoteCapability vote = new VoteCapability(spaces.get(REVIEWS), identity.agent(name), identity.peerId(), clock);
        group.provide(vote);    // advertised, and wired to @Ballot and @OnDecision on "reviews"

        node.startTicking(TICK);
        return new Peer(name, identity, node, runtime, discovery, spaces, facade, group, vote, codec, port);
    }

    /** An executor seat: its peer, its Raft log and the coordinator that routes its takes through it. */
    public record Seat(Peer peer, RaftLog raft, OrderedTakes ordered) {
    }

    /**
     * Forms the execution quorum. Every member is given the same fixed member list, and each
     * registers the coordinator for the actions space, which is what lets {@code @OrderedTake}
     * bind on that peer. The caller binds the executor agent on each seat.
     *
     * <p>Each log keeps its term, vote and entries in memory ({@code MemoryLogStore}, the default), so a
     * restarted executor rejoins with an empty log. {@code OrderedTakes.over(..., store)} takes a
     * {@code FileLogStore} per seat when the log must survive a restart; this demo does not, because
     * its executors live exactly as long as the JVM.
     */
    public static List<Seat> formExecutionQuorum(List<Peer> executors) {
        List<PeerId> members = executors.stream().map(Peer::peerId).toList();
        List<Seat> seats = new ArrayList<>();
        long seed = 9000L;
        for (Peer executor : executors) {
            OrderedTakes ordered = OrderedTakes.over(executor.group().pipes(), executor.codec(), executor.identity(),
                    executor.name(), members, InstantSource.system(), seed++, executor.space(ACTIONS));
            executor.group().ordered(ACTIONS, ordered);     // also advertises the Raft log
            seats.add(new Seat(executor, ordered.raft(), ordered));
        }
        return seats;
    }

    static void quietly(AutoCloseable closeable) {
        try {
            closeable.close();
        } catch (Exception e) {
            // closing a fleet member tolerates a peer that is already gone
        }
    }
}
