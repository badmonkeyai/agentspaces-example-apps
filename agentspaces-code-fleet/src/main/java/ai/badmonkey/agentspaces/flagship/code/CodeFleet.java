/*
 * Copyright 2026 Bad Monkey, Inc.
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *      https://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */
package ai.badmonkey.agentspaces.flagship.code;

import ai.badmonkey.agentspaces.agent.AgentBinder;
import ai.badmonkey.agentspaces.agent.AgentSpaces;
import ai.badmonkey.agentspaces.agent.TakeContext;
import ai.badmonkey.agentspaces.agent.annotation.AgentSpec;
import ai.badmonkey.agentspaces.agent.annotation.BidFunction;
import ai.badmonkey.agentspaces.agent.annotation.SpaceRef;
import ai.badmonkey.agentspaces.agent.annotation.SpaceTake;
import ai.badmonkey.agentspaces.api.ad.GroupAdvertisement;
import ai.badmonkey.agentspaces.api.space.Space;
import ai.badmonkey.agentspaces.api.ad.PeerAdvertisement;
import ai.badmonkey.agentspaces.api.space.ConflictStrategyType;
import ai.badmonkey.agentspaces.api.space.Lease;
import ai.badmonkey.agentspaces.api.space.Template;
import ai.badmonkey.agentspaces.common.id.GroupId;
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
import java.util.List;
import java.util.Map;
import java.util.function.ToDoubleFunction;

/**
 * The fleet engineering swarm: a repository's issues and migration steps become
 * task entries, coding agents bid for them through the AUCTION strategy by
 * declared expertise and cost, review agents take the completed changes, and CI
 * results flow back, all over a peer-to-peer fabric with no dispatcher.
 *
 * <p>Two spaces carry the work. The <b>issues</b> space runs the {@code AUCTION}
 * strategy: every coding agent prices each issue through its own bid function (a
 * cost model over the agent's expertise and the issue's difficulty), and the
 * space allocates each issue to the lowest bidder. A cheap generalist sweeps the
 * mechanical issues; an expensive specialist wins the hard ones in its area,
 * because its no-mismatch-penalty bid beats a generalist's inflated one. The
 * <b>changes</b> space runs {@code LEASE_RACE}: any review agent takes a
 * completed change, approves or rejects it, and on approval a CI result is
 * recorded. Because both takes are leased, a coding or review agent that dies
 * mid-task simply lets its lease lapse and the work reappears for another agent,
 * so a thousand-step migration survives any worker's death by construction.
 */
public final class CodeFleet {

    /** A repository task: an issue or a migration step, in some area. */
    public record Issue(String issueId, String area, int difficulty) {
    }

    /** A change a coding agent produced for an issue, priced at its winning bid. */
    public record CodeChange(String issueId, String area, String byAgent, double cost) {
    }

    /** A review agent's verdict on a change. */
    public record Review(String issueId, String byReviewer, boolean approved, String note) {
    }

    /** A CI result for an approved change. */
    public record CiResult(String issueId, boolean passed) {
    }

    /** One assembled peer: the fabric node, the AUCTION issue space, the review space. */
    public record Peer(String name, PeerNode node, GroupRuntime runtime,
                       ReplicatedSpace issues, ReplicatedSpace changes, AgentSpaces.GroupContext group) {

        /** Shuts the peer down. */
        public void close() {
            group.binder().close();
            changes.close();
            issues.close();
            node.close();
        }
    }

    /** The AUCTION space the coders bid in. */
    public static final String ISSUES = "issues";
    /** The review space: changes in, reviews and CI results out. */
    public static final String CHANGES = "changes";

    private static final String HOST = "127.0.0.1";

    private CodeFleet() {
    }

    /**
     * The code-fleet group. Its advertisement names AUCTION as the group's default
     * strategy, and each space still declares its own: {@link #startPeer} builds the
     * issues space with AUCTION and the changes space with the builder default,
     * LEASE_RACE. The founding is a literal text, so peers join by dialing a seed.
     */
    public static GroupAdvertisement group() {
        GroupId groupId = GroupId.fromFounding(
                "code-fleet-v1".getBytes(StandardCharsets.UTF_8));
        return new GroupAdvertisement("aspace://" + groupId.value(),
                PeerIdentity.generate().peerId(), groupId, Instant.EPOCH,
                Duration.ofDays(365), "code-fleet",
                GroupAdvertisement.MembershipPolicy.OPEN, ConflictStrategyType.AUCTION,
                GroupAdvertisement.GossipParameters.defaults());
    }

    /**
     * Assembles one peer. The issue space runs AUCTION and the change space runs
     * LEASE_RACE. The peer carries no bid function until a coder binds: the coder's
     * {@code @BidFunction} installs its cost model on the issue space.
     *
     * @param name     the peer's name, also the writer name of its replicas
     * @param port     the TCP port
     * @param seedPort an existing member's port, or 0 for the first
     * @return the running peer
     * @throws Exception if the port cannot be bound
     */
    public static Peer startPeer(String name, int port, int seedPort) throws Exception {
        PeerIdentity identity = PeerIdentity.generate();
        PeerNode node = PeerNode.builder(identity).build();
        node.listen(new TcpTransport(), HOST + ":" + port);
        List<PeerAdvertisement.Endpoint> seeds = seedPort == 0 ? List.of()
                : List.of(new PeerAdvertisement.Endpoint("tcp", HOST + ":" + seedPort, 0));
        GroupRuntime runtime = node.joinGroup(group(),
                new GroupMembership.Config(Duration.ofSeconds(30), Duration.ofSeconds(2), 2),
                seeds);
        // No bid on the builder: a coder's @BidFunction prices the AUCTION space at
        // bind time, and a coordinator or reviewer, which never takes an issue,
        // carries none. A space accepts one bid function per peer, so a placeholder
        // on a non-bidder would block the coder that needs the slot.
        ReplicatedSpace issues = ReplicatedSpace.builder(runtime, ISSUES, identity, name)
                .settleWindow(Duration.ofMillis(250))
                .strategy(ConflictStrategyType.AUCTION)
                .build();
        ReplicatedSpace changes = ReplicatedSpace.builder(runtime, CHANGES, identity, name)
                .settleWindow(Duration.ofMillis(150))
                .build();
        // The agents are annotated POJOs bound through the facade. With the renewing
        // subordinate identity factory (a certificate that renews at half of 24 h),
        // each one signs its changes with a certified key of its own, and its
        // @SpaceRef is a per-agent view of the replica, so "who won each issue" is
        // the authenticated, attested issuer of the change.
        AgentSpaces spaces = new AgentSpaces(identity, InstantSource.system(),
                agentName -> identity.renewingSubordinate(agentName, java.time.Duration.ofHours(24), java.time.InstantSource.system()));
        AgentSpaces.GroupContext group = spaces.register("code-fleet", runtime.id(), runtime, null);
        group.space(ISSUES, issues);
        group.space(CHANGES, changes);
        node.startTicking(Duration.ofMillis(250));
        return new Peer(name, node, runtime, issues, changes, group);
    }

    /**
     * A coder's cost model: {@code costPerUnit} times the issue's difficulty, tripled
     * when the issue's area is not {@code expertise}. The comparison is
     * {@code equals}, so an expertise that names no area, such as {@code "any"},
     * never matches and the price is tripled on every issue.
     *
     * @param expertise   the area this coder prices at its own rate
     * @param costPerUnit its price per unit of difficulty
     * @return the bid function over {@link Issue}s
     */
    public static ToDoubleFunction<Object> costModel(String expertise, double costPerUnit) {
        return entry -> {
            Issue issue = (Issue) entry;
            double base = costPerUnit * issue.difficulty();
            return issue.area().equals(expertise) ? base : base * 3.0;
        };
    }

    /**
     * A coder: bids for issues by its cost model and takes the ones it wins.
     * The take is a leased, exclusive {@code @SpaceTake}; the returned
     * {@link CodeChange} is written as the completion's result, and a copy goes
     * to the review space for the reviewers to take. Before it writes that copy,
     * the coder renews its take lease, which throws when a lower bid displaced
     * its claim, so a displaced coder writes no copy and no result. A coder told
     * to die after {@code dieAfter} changes crashes mid-take: it closes its own
     * binding and throws, so the take lease lapses and the issue reappears for
     * someone else. Closing the coder closes its binding.
     */
    @AgentSpec(name = "coder", description = "Bids on issues by expertise and codes the ones it wins",
            goals = {"code"})
    public static final class Coder implements AutoCloseable {
        private final String label;
        private final ToDoubleFunction<Object> costModel;
        private final int dieAfter;
        private int done;
        private volatile Issue abandoned;
        volatile AgentBinder.Bound binding;
        @SpaceRef(CHANGES)
        Space changes;

        public Coder(String label, ToDoubleFunction<Object> costModel, int dieAfter) {
            this.label = label;
            this.costModel = costModel;
            this.dieAfter = dieAfter;
        }

        @BidFunction(space = ISSUES)
        public double bid(Issue issue) {
            return costModel.applyAsDouble(issue);
        }

        @SpaceTake(space = ISSUES, lease = "5s", pollTimeout = "2s", resultLease = "1h")
        public CodeChange code(Issue issue) {
            if (dieAfter >= 0 && done >= dieAfter) {
                // Crash mid-take: stop this agent and abandon the held issue. The
                // binder never completes a take whose action threw, so the 5 s lease
                // lapses and the issue reappears for another coder.
                abandoned = issue;
                close();
                throw new IllegalStateException(label + " died mid-take");
            }
            double cost = costModel.applyAsDouble(issue);
            sleep(300); // the coding work
            // Still the holder? A lower bid can reach this replica after our settle
            // window and displace the claim. renew throws LeaseExpiredException then,
            // so a displaced coder writes no review copy and no result, and the
            // binder logs the failed action and returns the coder to its take loop.
            TakeContext.current().ifPresent(TakeContext::renew);
            CodeChange change = new CodeChange(issue.issueId(), issue.area(), label, cost);
            changes.write(change, Lease.of(Duration.ofHours(1))); // for review
            done++;
            return change; // completes the take with the change as its result
        }

        /**
         * Returns the issue this coder died holding, or {@code null} while it lives
         * or when it never reached its fatal take.
         *
         * @return the abandoned issue, or null
         */
        public Issue abandoned() {
            return abandoned;
        }

        /**
         * Returns whether this coder crashed mid-take on its {@code dieAfter}.
         *
         * @return true once it abandoned an issue
         */
        public boolean died() {
            return abandoned != null;
        }

        /** Stops the coder by closing its binding. */
        @Override
        public void close() {
            AgentBinder.Bound mine = binding;
            if (mine != null) {
                mine.close();
            }
        }
    }

    /**
     * Binds a coder on its peer.
     *
     * @param peer      the coder's peer
     * @param costModel its bid
     * @param dieAfter  changes to complete before dying mid-take, or -1 to live
     * @return the bound coder; close it to stop it, or ask it whether it died
     */
    public static Coder runCoder(Peer peer, ToDoubleFunction<Object> costModel,
                                 int dieAfter) {
        Coder coder = new Coder(peer.name(), costModel, dieAfter);
        coder.binding = peer.group().bind(coder);
        return coder;
    }

    /**
     * A reviewer: takes changes from the review space, approves those within its
     * skill, writes the {@link Review} as the completion's result and, for an
     * approval, a passing {@link CiResult}.
     */
    @AgentSpec(name = "reviewer", description = "Reviews changes and reports CI",
            goals = {"review"})
    public static final class Reviewer {
        private final String label;
        private final int skill;
        @SpaceRef(CHANGES)
        Space changes;

        public Reviewer(String label, int skill) {
            this.label = label;
            this.skill = skill;
        }

        @SpaceTake(space = CHANGES, lease = "5s", pollTimeout = "2s", resultLease = "1h")
        public Review review(CodeChange change) {
            sleep(150); // the review work
            boolean approved = change.cost() <= skill * 10.0;
            if (approved) {
                changes.write(new CiResult(change.issueId(), true), Lease.of(Duration.ofHours(1)));
            }
            return new Review(change.issueId(), label, approved, approved ? "LGTM" : "needs work");
        }
    }

    /**
     * Binds a reviewer on its peer.
     *
     * @param peer  the reviewer's peer
     * @param skill the largest change cost it will approve, in tens
     * @return the binding; close it to stop the reviewer
     */
    public static AutoCloseable runReviewer(Peer peer, int skill) {
        return peer.group().bind(new Reviewer(peer.name(), skill));
    }


    private static void sleep(long millis) {
        try {
            Thread.sleep(millis);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }

    /**
     * Runs the swarm: a coordinator publishes issues across three areas, three
     * coding agents of different expertise and price bid for them, and two
     * reviewers approve the changes with CI feedback.
     *
     * @param args unused
     * @throws Exception on startup failure
     */
    public static void main(String[] args) throws Exception {
        System.out.println("code-fleet: cost-aware coding swarm, no dispatcher\n");
        Peer coordinator = startPeer("coordinator", 7571, 0);
        Peer frontend = startPeer("coder-frontend", 7572, 7571);
        Peer backend = startPeer("coder-backend", 7573, 7571);
        Peer sweeper = startPeer("coder-sweeper", 7574, 7571);
        Peer reviewerA = startPeer("review-a", 7575, 7571);
        Peer reviewerB = startPeer("review-b", 7576, 7571);
        List<Peer> fleet = List.of(coordinator, frontend, backend, sweeper,
                reviewerA, reviewerB);
        List<AutoCloseable> agents = new ArrayList<>();
        try {
            // The sweeper dies after two changes, to show kill-tolerance.
            agents.add(runCoder(frontend, costModel("frontend", 3.0), -1));
            agents.add(runCoder(backend, costModel("backend", 3.0), -1));
            Coder sweeperCoder = runCoder(sweeper, costModel("any", 2.0), 2);
            agents.add(sweeperCoder);
            agents.add(runReviewer(reviewerA, 10));
            agents.add(runReviewer(reviewerB, 10));
            sleep(1500);

            String[] areas = {"frontend", "backend", "infra"};
            int issueCount = 9;
            for (int i = 1; i <= issueCount; i++) {
                coordinator.issues().write(new Issue("ISSUE-" + i, areas[i % 3],
                        1 + (i % 5)), Lease.of(Duration.ofMinutes(10)));
            }
            System.out.println(issueCount + " issues published across frontend/backend/infra;"
                    + " agents bid by expertise and cost:\n");

            for (int tick = 0; tick < 30; tick++) {
                // Count issues, not entries: a duplicate CiResult must not end the wait early.
                long ciPassed = coordinator.changes().readAll(Template.of(CiResult.class), 100)
                        .stream().filter(CiResult::passed).map(CiResult::issueId)
                        .distinct().count();
                long allocated = coordinator.issues()
                        .readAll(Template.of(CodeChange.class), 100).stream()
                        .map(CodeChange::issueId).distinct().count();
                System.out.printf("  allocated=%d in-review=%d ci-passed=%d%n",
                        allocated,
                        coordinator.changes().readAll(Template.of(CodeChange.class), 100).size(),
                        ciPassed);
                if (ciPassed >= issueCount) {
                    break;
                }
                sleep(1000);
            }

            System.out.println("\n== allocation (who won each issue, and at what cost) ==");
            // The AUCTION completions land on the issues space as CodeChange result
            // entries; the changes-space copies are taken and consumed by review.
            // Who won is the change's authenticated issuer, read with readAllIssued,
            // not the byAgent field the change declares (they agree here; only the
            // former is evidence). A displaced coder writes no result, so each issue has
            // one change; the merge keeps the lowest-cost one if a duplicate ever lands
            // inside a winner's renew-to-complete window.
            Map<String, ai.badmonkey.agentspaces.api.space.Space.Issued<CodeChange>> winners =
                    new java.util.TreeMap<>();
            coordinator.issues().readAllIssued(Template.of(CodeChange.class), 100).forEach(c ->
                    winners.merge(c.entry().issueId(), c,
                            (a, b) -> a.entry().cost() <= b.entry().cost() ? a : b));
            // Every coder is bound as "coder", so the issuer names the peer; the
            // change's byAgent label is the readable name. CodeFleetTest checks
            // that the two agree.
            winners.values().forEach(c -> System.out.printf(
                    "  %-9s %-9s -> %-16s cost %.0f  (%s, %s)%n",
                    c.entry().issueId(), c.entry().area(), c.entry().byAgent(), c.entry().cost(),
                    c.issuer().peer().display(), c.attestation()));
            Map<String, Long> perAgent = new java.util.TreeMap<>();
            winners.values().forEach(c -> perAgent.merge(c.entry().byAgent(), 1L, Long::sum));
            System.out.println("\nchanges per agent: " + perAgent);
            Issue orphan = sweeperCoder.abandoned();
            if (orphan == null) {
                System.out.println("\nThe sweeper never reached its third take, so nobody died in this run.");
            } else {
                double sweeperBid = costModel("any", 2.0).applyAsDouble(orphan);
                System.out.printf("%nThe sweeper died on %s (its bid was %.0f) after %d changes.%n",
                        orphan.issueId(), sweeperBid, perAgent.getOrDefault("coder-sweeper", 0L));
                var rerun = winners.get(orphan.issueId());
                if (rerun == null) {
                    System.out.println(orphan.issueId() + " had not been picked up again when the demo stopped waiting.");
                } else {
                    System.out.printf("Its lease lapsed and %s finished %s at cost %.0f.%n",
                            rerun.entry().byAgent(), orphan.issueId(), rerun.entry().cost());
                }
            }
            System.out.printf("%d of %d issues allocated, with no central dispatcher.%n",
                    winners.size(), issueCount);
        } finally {
            agents.forEach(agent -> {
                try {
                    agent.close();
                } catch (Exception ignored) {
                    // best effort
                }
            });
            fleet.forEach(Peer::close);
        }
    }
}
