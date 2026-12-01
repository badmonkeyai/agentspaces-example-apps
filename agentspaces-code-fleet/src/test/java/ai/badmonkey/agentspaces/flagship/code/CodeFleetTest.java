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

import ai.badmonkey.agentspaces.api.space.Lease;
import ai.badmonkey.agentspaces.api.space.Template;
import ai.badmonkey.agentspaces.flagship.code.CodeFleet.CiResult;
import ai.badmonkey.agentspaces.flagship.code.CodeFleet.CodeChange;
import ai.badmonkey.agentspaces.flagship.code.CodeFleet.Coder;
import ai.badmonkey.agentspaces.flagship.code.CodeFleet.Issue;
import ai.badmonkey.agentspaces.flagship.code.CodeFleet.Peer;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;

import java.io.IOException;
import java.net.ServerSocket;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.TreeSet;
import java.util.stream.Collectors;

import static org.assertj.core.api.Assertions.assertThat;

/** The coding swarm over real TCP: AUCTION allocation, review + CI, kill-tolerance. */
class CodeFleetTest {

    private static int freePort() throws IOException {
        try (ServerSocket socket = new ServerSocket(0, 50, java.net.InetAddress.getLoopbackAddress())) {
            return socket.getLocalPort();
        }
    }

    @Test
    @Timeout(150)
    void everyIssueIsAllocatedReviewedAndPassesCiDespiteAWorkerDying() throws Exception {
        int seed = freePort();
        Peer coordinator = CodeFleet.startPeer("coordinator", seed, 0);
        Peer frontend = CodeFleet.startPeer("coder-frontend", freePort(), seed);
        Peer backend = CodeFleet.startPeer("coder-backend", freePort(), seed);
        Peer sweeper = CodeFleet.startPeer("coder-sweeper", freePort(), seed);
        Peer reviewerA = CodeFleet.startPeer("review-a", freePort(), seed);
        Peer reviewerB = CodeFleet.startPeer("review-b", freePort(), seed);
        List<Peer> fleet = List.of(coordinator, frontend, backend, sweeper,
                reviewerA, reviewerB);
        List<AutoCloseable> agents = new ArrayList<>();
        try {
            agents.add(CodeFleet.runCoder(frontend, CodeFleet.costModel("frontend", 3.0), -1));
            agents.add(CodeFleet.runCoder(backend, CodeFleet.costModel("backend", 3.0), -1));
            Coder sweeperCoder = CodeFleet.runCoder(sweeper, CodeFleet.costModel("any", 2.0), 2);
            agents.add(sweeperCoder);
            agents.add(CodeFleet.runReviewer(reviewerA, 10));
            agents.add(CodeFleet.runReviewer(reviewerB, 10));
            FleetWaits.formed("code.fleet.formed", fleet.stream().map(Peer::runtime).toList(),
                    fleet.stream().map(p -> p.node().peerId()).toList());

            String[] areas = {"frontend", "backend", "infra"};
            int issueCount = 9;
            for (int i = 1; i <= issueCount; i++) {
                coordinator.issues().write(new Issue("ISSUE-" + i, areas[i % 3],
                        1 + (i % 5)), Lease.of(Duration.ofMinutes(10)));
            }

            // Every issue eventually produces an approved change that passes CI,
            // even though the sweeper dies after two changes. The check is on
            // distinct issue ids, so a duplicate CiResult cannot stand in for a
            // missing issue.
            Set<String> expected = new TreeSet<>();
            for (int i = 1; i <= issueCount; i++) {
                expected.add("ISSUE-" + i);
            }
            List<CiResult> ci = awaitCi(coordinator, issueCount, Duration.ofSeconds(120));
            assertThat(ci.stream().map(CiResult::issueId).collect(Collectors.toSet())).isEqualTo(expected);
            assertThat(ci).allSatisfy(r -> assertThat(r.passed()).isTrue());

            // Every issue was allocated: the AUCTION completions land in the issues
            // space as CodeChange result entries (the changes space copies are taken
            // and consumed by review, becoming Review entries). Await them settling.
            List<CodeChange> changes = awaitAllocations(coordinator, issueCount,
                    Duration.ofSeconds(30));
            Set<String> changedIssues = changes.stream().map(CodeChange::issueId)
                    .collect(Collectors.toSet());
            assertThat(changedIssues).isEqualTo(expected);

            // The swarm distributed the work: more than one agent produced changes,
            // and the crashed sweeper produced at most the two it managed before dying.
            long sweeperChanges = changes.stream()
                    .filter(c -> c.byAgent().equals("coder-sweeper")).count();
            assertThat(sweeperChanges).isLessThanOrEqualTo(2);
            Set<String> agentsThatWorked = changes.stream().map(CodeChange::byAgent)
                    .collect(Collectors.toSet());
            assertThat(agentsThatWorked).hasSizeGreaterThanOrEqualTo(2);
            // The sweeper died, and its work came back: it crashed holding an issue
            // (nobody else could have made it), its lease lapsed, and another coder
            // completed that issue and passed CI.
            assertThat(sweeperCoder.died()).as("the sweeper reached its third take and died").isTrue();
            String orphan = sweeperCoder.abandoned().issueId();
            assertThat(changes).filteredOn(c -> c.issueId().equals(orphan))
                    .isNotEmpty()
                    .allSatisfy(c -> assertThat(c.byAgent()).isNotEqualTo("coder-sweeper"));
            assertThat(ci).extracting(CiResult::issueId).contains(orphan);
            // Attribution is evidence: every change's declared author is
            // its authenticated issuer, and every change is signed by that agent's own
            // certified key.
            java.util.Map<String, ai.badmonkey.agentspaces.common.id.PeerId> peerOf = new java.util.HashMap<>();
            for (Peer peer : fleet) {
                peerOf.put(peer.name(), peer.node().peerId());
            }
            assertThat(coordinator.issues().readAllIssued(Template.of(CodeChange.class), 100))
                    .isNotEmpty()
                    .allSatisfy(issued -> {
                        assertThat(issued.issuer().localName()).isEqualTo("coder");
                        assertThat(issued.issuer().peer()).isEqualTo(peerOf.get(issued.entry().byAgent()));
                        assertThat(issued.attestation())
                                .isEqualTo(ai.badmonkey.agentspaces.api.space.Space.Attestation.AGENT_ATTESTED);
                    });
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

    /** Awaits CI results for {@code distinctIssues} different issues, counting issues, not entries (measured). */
    private static List<CiResult> awaitCi(Peer peer, int distinctIssues, Duration timeout) {
        return FleetWaits.value("code.ci.reported", timeout, Duration.ofMillis(250), () -> {
            List<CiResult> ci = peer.changes().readAll(Template.of(CiResult.class), 100);
            return ci.stream().map(CiResult::issueId).distinct().count() >= distinctIssues
                    ? Optional.of(ci) : Optional.empty();
        });
    }

    /** Awaits the AUCTION completions (CodeChange result entries) on the issues space (measured). */
    private static List<CodeChange> awaitAllocations(Peer peer, int distinctIssues, Duration timeout) {
        return FleetWaits.value("code.issues.allocated", timeout, Duration.ofMillis(250), () -> {
            List<CodeChange> changes = peer.issues().readAll(Template.of(CodeChange.class), 100);
            return changes.stream().map(CodeChange::issueId).distinct().count() >= distinctIssues
                    ? Optional.of(changes) : Optional.empty();
        });
    }
}
