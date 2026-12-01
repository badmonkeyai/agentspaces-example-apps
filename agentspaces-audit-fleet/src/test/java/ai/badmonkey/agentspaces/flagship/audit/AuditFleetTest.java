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
package ai.badmonkey.agentspaces.flagship.audit;

import ai.badmonkey.agentspaces.api.ad.AgentCard;
import ai.badmonkey.agentspaces.api.ad.CapabilityAdvertisement;
import ai.badmonkey.agentspaces.api.space.Lease;
import ai.badmonkey.agentspaces.api.space.Template;
import ai.badmonkey.agentspaces.capabilities.vote.VoteCapability;
import ai.badmonkey.agentspaces.common.codec.CborCodec;
import ai.badmonkey.agentspaces.flagship.audit.AuditFleet.AdjudicatedFinding;
import ai.badmonkey.agentspaces.flagship.audit.AuditFleet.AuditReport;
import ai.badmonkey.agentspaces.flagship.audit.AuditFleet.AuditTarget;
import ai.badmonkey.agentspaces.flagship.audit.AuditFleet.Finding;
import ai.badmonkey.agentspaces.flagship.audit.AuditFleet.Panel;
import ai.badmonkey.agentspaces.flagship.audit.AuditFleet.Peer;
import ai.badmonkey.agentspaces.peering.blocks.BlockExchange;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;

import java.io.IOException;
import java.net.ServerSocket;
import java.time.Duration;
import java.time.Instant;
import java.time.InstantSource;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.BooleanSupplier;
import java.util.function.Function;
import java.util.stream.Collectors;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * The audit panel over real TCP: multi-disciplinary scanning, signed quorum
 * adjudication with cross-discipline trust, a rolled-up risk verdict, an electorate
 * of exactly the three panelist peers, a lead that keeps what it cannot yet record,
 * and cards and advertisements that a long-running peer keeps alive.
 */
class AuditFleetTest {

    /** The four planted problems of the release under audit. */
    private static final String[] PLANTED = {
            "SEC-1|SECURITY|95|CRITICAL|hardcoded database credential",
            "LIC-1|LICENSING|85|HIGH|GPL-3.0 dependency in a proprietary artifact",
            "PRIV-1|PRIVACY|70|MEDIUM|customer email logged at DEBUG",
            "SEC-2|SECURITY|55|LOW|stack traces returned verbatim"};

    private static AuditTarget planted() {
        return AuditFleet.target("release-7.4.0", "billing-service 7.4.0", PLANTED);
    }

    /** The four peers and seven agents of the demo, started over free ports; a test may add more peers. */
    private static final class Fleet implements AutoCloseable {
        final Panel panel = Panel.generate();
        final int seedPort;
        final Peer security;
        final Peer licensing;
        final Peer privacy;
        final Peer lead;
        final List<Peer> peers = new ArrayList<>();
        final List<AutoCloseable> agents = new ArrayList<>();

        Fleet() throws Exception {
            seedPort = freePort();
            security = join("audit-security", "SECURITY", seedPort, 0);
            licensing = join("audit-licensing", "LICENSING", freePort(), seedPort);
            privacy = join("audit-privacy", "PRIVACY", freePort(), seedPort);
            lead = join("audit-lead", "LEAD", freePort(), seedPort);
            agents.add(AuditFleet.runScanner(security));
            agents.add(AuditFleet.runScanner(licensing));
            agents.add(AuditFleet.runScanner(privacy));
            agents.add(AuditFleet.runPanelist(security));
            agents.add(AuditFleet.runPanelist(licensing));
            agents.add(AuditFleet.runPanelist(privacy));
            agents.add(AuditFleet.runLead(lead));
        }

        /** Waits until every peer of the fleet knows every other: what a fixed 1.5 s sleep stood for. */
        void formed() {
            FleetWaits.formed("audit.fleet.formed", peers.stream().map(Peer::runtime).toList(),
                    peers.stream().map(p -> p.node().peerId()).toList());
        }

        /** Starts one more peer in the fleet's group; a discipline with no seat on the panel is not a voter. */
        Peer join(String name, String discipline) throws Exception {
            return join(name, discipline, freePort(), seedPort);
        }

        private Peer join(String name, String discipline, int port, int seed) throws Exception {
            Peer peer = AuditFleet.startPeer(panel, name, discipline, port, seed);
            peers.add(peer);
            return peer;
        }

        @Override
        public void close() {
            agents.forEach(agent -> {
                try {
                    agent.close();
                } catch (Exception ignored) {
                    // best effort
                }
            });
            peers.forEach(Peer::close);
        }
    }

    /** A measured wait polling every 100 ms, as before; true once the condition holds, a failure at the ceiling. */
    private static boolean await(String metric, Duration timeout, BooleanSupplier condition) {
        return FleetWaits.until(metric, timeout, Duration.ofMillis(100), condition);
    }

    private static int freePort() throws IOException {
        try (ServerSocket socket = new ServerSocket(0, 50, java.net.InetAddress.getLoopbackAddress())) {
            return socket.getLocalPort();
        }
    }

    /**
     * QA4 A4-3: the fleet's vote capability is discoverable. A capability nobody
     * registers on a CapabilityRuntime is never advertised, so a consumer looking
     * for {@code aspace:cap/vote} through discovery finds nothing and the SPEC §8
     * pattern — find the provider, then use it — cannot work against our own
     * flagship. Registering it is also what puts it on the peer's clock.
     */
    @Test
    @Timeout(120)
    void theVoteCapabilityIsAdvertisedToTheFleet() throws Exception {
        Panel panel = Panel.generate();
        int seedPort = freePort();
        Peer lead = AuditFleet.startPeer(panel, "cap-lead", "SECURITY", seedPort, 0);
        Peer other = AuditFleet.startPeer(panel, "cap-other", "PRIVACY", freePort(), seedPort);
        try {
            FleetWaits.until("audit.vote.advertised", Duration.ofSeconds(60), Duration.ofMillis(250),
                    () -> !other.capabilities().providersOf(VoteCapability.TYPE).isEmpty());
            assertThat(other.capabilities().providersOf(VoteCapability.TYPE))
                    .as("the other peer discovers the lead's vote capability")
                    .isNotEmpty();
            assertThat(lead.capabilities().isDrivenByPeerTick())
                    .as("and it rides the peer clock").isTrue();
        } finally {
            lead.close();
            other.close();
        }
    }


    @Test
    @Timeout(120)
    void thePanelConfirmsBackedFindingsDismissesUnbackedOnesAndScoresTheRisk()
            throws Exception {
        try (Fleet fleet = new Fleet()) {
            Peer security = fleet.security;
            Peer licensing = fleet.licensing;
            Peer privacy = fleet.privacy;
            Peer lead = fleet.lead;
            fleet.formed();

            AuditTarget target = planted();
            security.audit().write(target, Lease.of(Duration.ofHours(2)));

            AuditReport report = awaitReport(lead, Duration.ofSeconds(90));
            assertThat(report).as("the lead assembled a report").isNotNull();

            // The risk verdict is HIGH: a confirmed CRITICAL finding.
            assertThat(report.riskVerdict()).isEqualTo("HIGH");
            assertThat(report.confirmed()).isEqualTo(3);
            assertThat(report.dismissed()).isEqualTo(1);
            assertThat(report.confirmedFindings())
                    .containsExactlyInAnyOrder("SEC-1", "LIC-1", "PRIV-1");

            // The provenance is the block CID the target's own entry carries: the
            // hash of the encoded record, evidence bytes and planted issues included.
            String expectedCid = security.audit()
                    .recordOf(security.audit().readAllEntries(Template.of(AuditTarget.class), 1)
                            .get(0).entryId())
                    .orElseThrow().payloadRef();
            assertThat(expectedCid).isEqualTo(BlockExchange.cidOf(CborCodec.defaultCodec().toBytes(target)));
            assertThat(report.targetCid()).isEqualTo(expectedCid);

            Map<String, AdjudicatedFinding> byId = lead.audit()
                    .readAll(Template.of(AdjudicatedFinding.class), 200).stream()
                    .collect(Collectors.toMap(AdjudicatedFinding::findingId, Function.identity()));

            // The unanimous, clear findings carried the whole panel.
            assertThat(byId.get("SEC-1").verdict()).isEqualTo("CONFIRMED");
            assertThat(byId.get("SEC-1").confirmVotes()).isEqualTo(3);

            // A privacy concern the licensing specialist discounted still carried,
            // on the strength of the security specialist backing it: 2 to 1.
            assertThat(byId.get("PRIV-1").verdict()).isEqualTo("CONFIRMED");
            assertThat(byId.get("PRIV-1").confirmVotes()).isEqualTo(2);
            assertThat(byId.get("PRIV-1").dismissVotes()).isEqualTo(1);

            // A low-confidence finding only its own author believed was dismissed.
            assertThat(byId.get("SEC-2").verdict()).isEqualTo("DISMISSED");
            assertThat(byId.get("SEC-2").confirmVotes()).isEqualTo(1);
            assertThat(byId.get("SEC-2").dismissVotes()).isEqualTo(2);

            // Each adjudication carried the target's block CID: the audit trail.
            assertThat(byId.values()).allSatisfy(a ->
                    assertThat(a.targetCid()).isEqualTo(expectedCid));

            // And the trail is attributable: every adjudication and the report are
            // signed by their agent's own certified key (QA4 A4-7), so the fleet can
            // hold the panelist, not merely its host peer, to the verdict.
            assertThat(lead.audit().readAllIssued(Template.of(AdjudicatedFinding.class), 200))
                    .hasSize(4)
                    .allSatisfy(issued -> {
                        assertThat(issued.issuer()).isEqualTo(lead.node().identity().agent("audit-lead"));
                        assertThat(issued.attestation())
                                .isEqualTo(ai.badmonkey.agentspaces.api.space.Space.Attestation.AGENT_ATTESTED);
                    });
            // The ballots behind them came from three panelists on three peers, each
            // signing with its own certified key.
            assertThat(lead.votes().readAllIssued(Template.of(VoteCapability.Ballot.class), 200))
                    .isNotEmpty()
                    .allSatisfy(issued -> assertThat(issued.attestation())
                            .isEqualTo(ai.badmonkey.agentspaces.api.space.Space.Attestation.AGENT_ATTESTED))
                    .extracting(issued -> issued.issuer().peer())
                    .containsOnly(security.node().peerId(), licensing.node().peerId(), privacy.node().peerId());
            assertThat(lead.audit().readAllIssued(Template.of(AuditReport.class), 10))
                    .singleElement().satisfies(issued -> {
                        assertThat(issued.issuer()).isEqualTo(lead.node().identity().agent("audit-lead"));
                        assertThat(issued.attestation())
                                .isEqualTo(ai.badmonkey.agentspaces.api.space.Space.Attestation.AGENT_ATTESTED);
                    });
        }
    }

    /**
     * The electorate is the three panelist peers. A fourth peer's ballot is authentic
     * and replicates to every member, and the tally still ignores it: without the
     * grant it would make SEC-2 a 2 to 2 tie, and a tie goes to CONFIRMED.
     */
    @Test
    @Timeout(120)
    void aFourthPeersBallotIsIgnoredAndSec2StaysDismissed() throws Exception {
        try (Fleet fleet = new Fleet()) {
            Peer outsider = fleet.join("audit-outsider", "OUTSIDER");
            fleet.formed();
            fleet.security.audit().write(planted(), Lease.of(Duration.ofHours(2)));
            assertThat(awaitReport(fleet.lead, Duration.ofSeconds(90))).isNotNull();
            assertThat(fleet.lead.vote().decision("SEC-2")).hasValueSatisfying(decision -> {
                assertThat(decision.winner()).isEqualTo("DISMISSED");
                assertThat(decision.tally()).containsEntry("CONFIRMED", 1).containsEntry("DISMISSED", 2);
            });

            // The outsider's own capability, built by startPeer, refuses to cast.
            assertThat(await("audit.proposal.replicated", Duration.ofSeconds(30), () -> outsider.vote().proposal("SEC-2").isPresent()))
                    .as("the outsider's replica holds the proposal").isTrue();
            assertThatThrownBy(() -> outsider.vote().castBallot("SEC-2", "CONFIRMED",
                    Lease.of(Duration.ofHours(2))))
                    .isInstanceOf(IllegalStateException.class).hasMessageContaining("not permitted VOTE");

            // A capability with no authorizer, built by a peer that wants its way,
            // signs a real ballot as the outsider's agent; it reaches every replica.
            VoteCapability open = new VoteCapability(outsider.votes(), outsider.votes().writer().orElseThrow(),
                    outsider.node().peerId(), InstantSource.system());
            open.castBallot("SEC-2", "CONFIRMED", Lease.of(Duration.ofHours(2)));
            for (Peer replica : List.of(fleet.security, fleet.licensing, fleet.privacy, fleet.lead)) {
                assertThat(await("audit.ballot.replicated", Duration.ofSeconds(30), () -> replica.votes()
                        .readAllIssued(Template.of(VoteCapability.Ballot.class), 200).stream()
                        .anyMatch(issued -> issued.issuer().peer().equals(outsider.node().peerId()))))
                        .as(replica.name() + " holds the outsider's ballot").isTrue();
            }

            // Every replica still counts three peers' ballots for SEC-2, and the decision
            // is the one the lead recorded.
            for (Peer replica : List.of(fleet.security, fleet.licensing, fleet.privacy, fleet.lead)) {
                assertThat(replica.vote().tally("SEC-2")).as(replica.name())
                        .containsEntry("CONFIRMED", 1).containsEntry("DISMISSED", 2);
                assertThat(replica.vote().decision("SEC-2").orElseThrow().winner())
                        .as(replica.name()).isEqualTo("DISMISSED");
            }
            assertThat(fleet.lead.audit().readAll(Template.of(AdjudicatedFinding.class), 200).stream()
                    .filter(a -> a.findingId().equals("SEC-2")))
                    .singleElement().satisfies(a -> assertThat(a.verdict()).isEqualTo("DISMISSED"));
        }
    }

    /**
     * A decision fires once per replica, so a lead whose reads time out must keep the
     * finding rather than forget it: it stays pending, and the next call records it.
     */
    @Test
    @Timeout(60)
    void aDecisionTheLeadCannotYetRecordStaysPendingUntilItsRecordsArrive() throws Exception {
        Peer peer = AuditFleet.startPeer(Panel.generate(), "audit-lead", "LEAD", freePort(), 0);
        try {
            AuditFleet.Lead lead = new AuditFleet.Lead(peer, Duration.ofMillis(200));
            lead.adjudicate(new VoteCapability.Decision("SEC-1", "CONFIRMED",
                    Map.of("CONFIRMED", 3, "DISMISSED", 0)));
            // Neither the target nor the finding is here: every read timed out.
            assertThat(lead.pending()).containsExactly("SEC-1");
            assertThat(peer.audit().readAll(Template.of(AdjudicatedFinding.class), 10)).isEmpty();

            AuditTarget target = AuditFleet.target("release-1", "one finding",
                    "SEC-1|SECURITY|95|CRITICAL|hardcoded database credential");
            peer.audit().write(target, Lease.of(Duration.ofHours(2)));
            peer.audit().write(new Finding("SEC-1", "release-1", "SECURITY", 95, "CRITICAL",
                    "hardcoded database credential", "audit-security"), Lease.of(Duration.ofHours(2)));
            lead.settle();

            assertThat(lead.pending()).isEmpty();
            assertThat(peer.audit().readAll(Template.of(AdjudicatedFinding.class), 10))
                    .singleElement().satisfies(a -> {
                        assertThat(a.findingId()).isEqualTo("SEC-1");
                        assertThat(a.verdict()).isEqualTo("CONFIRMED");
                    });
            // One finding on the target, so the last adjudication also wrote the report.
            assertThat(peer.audit().read(Template.of(AuditReport.class)))
                    .hasValueSatisfying(report -> assertThat(report.confirmedFindings()).containsExactly("SEC-1"));
        } finally {
            peer.close();
        }
    }

    /**
     * Cards and capability advertisements are leased for 15 minutes. The peer's tick
     * re-publishes them, so a fleet that runs for hours keeps them; with the refresh
     * period cut to 300 ms, a member sees both issue times move.
     */
    @Test
    @Timeout(120)
    void thePeerTickRepublishesCardsAndAdvertisements() throws Exception {
        Panel panel = Panel.generate();
        int seedPort = freePort();
        Duration refresh = Duration.ofMillis(300);
        Peer publisher = AuditFleet.startPeer(panel, "audit-security", "SECURITY", seedPort, 0, refresh);
        Peer member = AuditFleet.startPeer(panel, "audit-privacy", "PRIVACY", freePort(), seedPort, refresh);
        try (AutoCloseable scanner = AuditFleet.runScanner(publisher)) {
            assertThat(await("audit.card.seen", Duration.ofSeconds(30), () -> issuedCard(member, publisher).isPresent()
                    && issuedAdvertisement(member, publisher).isPresent()))
                    .as("the member sees the publisher's card and vote advertisement").isTrue();
            Instant firstCard = issuedCard(member, publisher).orElseThrow();
            Instant firstAdvertisement = issuedAdvertisement(member, publisher).orElseThrow();
            assertThat(await("audit.card.republished", Duration.ofSeconds(30), () ->
                    issuedCard(member, publisher).orElseThrow().isAfter(firstCard)
                            && issuedAdvertisement(member, publisher).orElseThrow().isAfter(firstAdvertisement)))
                    .as("both were re-published without anyone asking").isTrue();
        } finally {
            publisher.close();
            member.close();
        }
    }

    private static Optional<Instant> issuedCard(Peer viewer, Peer publisher) {
        return viewer.discovery().find(AgentCard.class,
                        card -> card.issuer().equals(publisher.node().peerId())).stream()
                .map(AgentCard::issued).max(Instant::compareTo);
    }

    private static Optional<Instant> issuedAdvertisement(Peer viewer, Peer publisher) {
        return viewer.capabilities().providersOf(VoteCapability.TYPE).stream()
                .filter(ad -> ad.issuer().equals(publisher.node().peerId()))
                .map(CapabilityAdvertisement::issued).max(Instant::compareTo);
    }

    /** Waits for the lead's report, polling every 250 ms as before; a failure at the ceiling. */
    private static AuditReport awaitReport(Peer peer, Duration timeout) {
        return FleetWaits.value("audit.report.assembled", timeout, Duration.ofMillis(250),
                () -> peer.audit().read(Template.of(AuditReport.class)));
    }
}
