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
package ai.badmonkey.agentspaces.flagship.intake;

import ai.badmonkey.agentspaces.api.space.Lease;
import ai.badmonkey.agentspaces.api.space.Space;
import ai.badmonkey.agentspaces.api.space.Template;
import ai.badmonkey.agentspaces.common.id.AgentId;
import ai.badmonkey.agentspaces.flagship.intake.IntakeFleet.ApprovedField;
import ai.badmonkey.agentspaces.flagship.intake.IntakeFleet.Extraction;
import ai.badmonkey.agentspaces.flagship.intake.IntakeFleet.Filing;
import ai.badmonkey.agentspaces.flagship.intake.IntakeFleet.Peer;
import ai.badmonkey.agentspaces.flagship.intake.IntakeFleet.ReviewItem;
import ai.badmonkey.agentspaces.flagship.intake.IntakeFleet.Scan;
import ai.badmonkey.agentspaces.measure.Direction;
import ai.badmonkey.agentspaces.measure.Measure;
import ai.badmonkey.agentspaces.measure.Unit;
import ai.badmonkey.agentspaces.peering.blocks.BlockExchange;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;

import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;

/** The intake pipeline over real TCP: extraction, quorum, review routing, filing. */
class IntakeFleetTest {

    @Test
    @Timeout(120)
    void theFleetFilesLegibleScansAndReviewsIllegibleOnesWithProvenance() throws Exception {
        int seedPort = freePort();
        Peer coordinator = IntakeFleet.startPeer("coordinator", seedPort, 0);
        Peer careful = IntakeFleet.startPeer("extract-careful", freePort(), seedPort);
        Peer fast = IntakeFleet.startPeer("extract-fast", freePort(), seedPort);
        Peer cheap = IntakeFleet.startPeer("extract-cheap", freePort(), seedPort);
        Peer adjudicator = IntakeFleet.startPeer("adjudicator", freePort(), seedPort);
        Peer auditor = IntakeFleet.startPeer("auditor", freePort(), seedPort);
        List<Peer> fleet = List.of(coordinator, careful, fast, cheap, adjudicator, auditor);
        List<AutoCloseable> agents = new ArrayList<>();
        try {
            agents.add(IntakeFleet.runExtractor(careful, 90));
            agents.add(IntakeFleet.runExtractor(fast, 70));
            agents.add(IntakeFleet.runExtractor(cheap, 40));
            agents.add(IntakeFleet.runAdjudicator(adjudicator, 2, 55, 3));
            agents.add(IntakeFleet.runAuditor(auditor, IntakeFleet.adjudicatorId(adjudicator)));
            FleetWaits.formed("intake.fleet.formed", fleet.stream().map(Peer::runtime).toList(),
                    fleet.stream().map(p -> p.node().peerId()).toList());

            // Two legible scans (all/most extractors read them) and one that is
            // barely legible (only the careful extractor might get it), which
            // should fail quorum and route to review.
            coordinator.intake().write(IntakeFleet.scan("scan-a", "TP-11111", "$4,200", 30),
                    Lease.of(Duration.ofHours(2)));
            coordinator.intake().write(IntakeFleet.scan("scan-b", "TP-22222", "$18,750", 60),
                    Lease.of(Duration.ofHours(2)));
            coordinator.intake().write(IntakeFleet.scan("scan-c", "TP-33333", "$903,010", 98),
                    Lease.of(Duration.ofHours(2)));

            List<Filing> filings = awaitFilings(auditor, 2, Duration.ofSeconds(60));
            assertThat(filings).extracting(Filing::scanId)
                    .contains("scan-a", "scan-b");

            // The two legible scans filed with the correct field values.
            Filing a = filings.stream().filter(f -> f.scanId().equals("scan-a"))
                    .findFirst().orElseThrow();
            assertThat(a.fields()).containsEntry("taxpayerId", "TP-11111")
                    .containsEntry("amount", "$4,200");

            // The filing's provenance is the scan's real content hash.
            String expectedCid = BlockExchange.cidOf(
                    IntakeFleet.scan("scan-a", "TP-11111", "$4,200", 30).image());
            assertThat(a.scanContentHash()).isEqualTo(expectedCid);
            // The provenance lists the extractors that agreed with the filed values. All
            // three read scan-a, but the fleet files as soon as a quorum agrees, so at
            // least two of the three are on file when it does.
            List<String> allExtractors = List.of(careful, fast, cheap).stream()
                    .map(p -> p.node().identity().agent("extractor").encoded()).toList();
            assertThat(a.contributingExtractors()).hasSizeGreaterThanOrEqualTo(2)
                    .isSubsetOf(allExtractors);
            // The cheap extractor misread scan-b, so it dissented: only the other two are listed.
            Filing b = filings.stream().filter(f -> f.scanId().equals("scan-b"))
                    .findFirst().orElseThrow();
            assertThat(b.contributingExtractors()).containsExactlyInAnyOrder(
                    careful.node().identity().agent("extractor").encoded(),
                    fast.node().identity().agent("extractor").encoded());

            // The barely-legible scan reached the human review queue, not a filing.
            // The review entry replicates on its own schedule, so wait for it rather than
            // reading once right after the filings arrived.
            List<ReviewItem> reviews = FleetWaits.value("intake.review.queued", Duration.ofSeconds(30),
                    Duration.ofMillis(100), () -> {
                        List<ReviewItem> all = adjudicator.intake().readAll(Template.of(ReviewItem.class), 100);
                        return all.stream().anyMatch(r -> "scan-c".equals(r.scanId()))
                                ? Optional.of(all) : Optional.empty();
                    });
            assertThat(reviews).extracting(ReviewItem::scanId).contains("scan-c");
            // A fresh read of the auditor's replica, now that the review item exists, not the
            // list read before it: scan-c has no filing.
            assertThat(auditor.intake().readAll(Template.of(Filing.class), 100))
                    .extracting(Filing::scanId).doesNotContain("scan-c");

            // Approvals carry the vote count and the deciding adjudicator's authenticated id.
            List<ApprovedField> approved = adjudicator.intake()
                    .readAll(Template.of(ApprovedField.class), 100);
            assertThat(approved).allSatisfy(f -> {
                assertThat(f.votes()).isGreaterThanOrEqualTo(2);
                assertThat(f.decidedBy()).isEqualTo(adjudicator.node().identity().agent("adjudicator").encoded());
            });
            // Provenance names authenticated agents, and every link in the chain is
            // signed by its agent's own certified key (QA4 A4-7).
            // Each contributing extractor is an authenticated agent on a distinct peer.
            assertThat(a.contributingExtractors()).allSatisfy(id ->
                    assertThat(id).matches("z[1-9A-HJ-NP-Za-km-z]+/extractor"));
            assertThat(a.contributingExtractors().stream().map(id -> id.split("/")[0]).distinct().count())
                    .isEqualTo(a.contributingExtractors().size());
            // Every link, read fresh from the auditor's replica: the scans (3), the
            // extractions (3 extractors x 2 fields x 3 scans), the approvals (2 fields x
            // 2 scans), the review items (2 fields of scan-c) and the filings (2) are each
            // AGENT_ATTESTED under the local name of the agent that wrote them.
            assertEveryLinkAttested(auditor, Scan.class, "coordinator", 3);
            assertEveryLinkAttested(auditor, Extraction.class, "extractor", 18);
            assertEveryLinkAttested(auditor, ApprovedField.class, "adjudicator", 4);
            assertEveryLinkAttested(auditor, ReviewItem.class, "adjudicator", 2);
            assertEveryLinkAttested(auditor, Filing.class, "auditor", 2);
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

    private static int freePort() throws java.io.IOException {
        try (java.net.ServerSocket socket = new java.net.ServerSocket(0)) {
            return socket.getLocalPort();
        }
    }

    private static List<Filing> awaitFilings(Peer auditor, int atLeast, Duration timeout) {
        return FleetWaits.value("intake.filing.written", timeout, Duration.ofMillis(250), () -> {
            List<Filing> filings = auditor.intake().readAll(Template.of(Filing.class), 100);
            return filings.size() >= atLeast ? Optional.of(filings) : Optional.empty();
        });
    }

    /** Reads every entry of one type, with its issuer, until at least {@code atLeast} have arrived (measured). */
    private static <T> List<Space.Issued<T>> awaitIssued(Peer peer, Class<T> type, int atLeast,
                                                         Duration timeout) {
        return FleetWaits.value("intake.entries.replicated", timeout, Duration.ofMillis(100), () -> {
            List<Space.Issued<T>> issued = peer.intake().readAllIssued(Template.of(type), 1000);
            return issued.size() >= atLeast ? Optional.of(issued) : Optional.empty();
        });
    }

    /** Asserts that every entry of a type on a peer's replica is attested to the named agent's own key. */
    private static <T> void assertEveryLinkAttested(Peer peer, Class<T> type, String agentName,
                                                    int atLeast) throws InterruptedException {
        assertThat(awaitIssued(peer, type, atLeast, Duration.ofSeconds(30)))
                .as(type.getSimpleName())
                .hasSizeGreaterThanOrEqualTo(atLeast)
                .allSatisfy(issued -> {
                    assertThat(issued.attestation()).isEqualTo(Space.Attestation.AGENT_ATTESTED);
                    assertThat(issued.issuer().localName()).isEqualTo(agentName);
                });
    }

    /** Reads until at least one review item exists for every field of the scan (measured). */
    private static List<ReviewItem> awaitReviews(Peer peer, String scanId, Duration timeout) {
        return FleetWaits.value("intake.review.every-field", timeout, Duration.ofMillis(100), () -> {
            List<ReviewItem> reviews = peer.intake().readAll(Template.of(ReviewItem.class), 100).stream()
                    .filter(r -> r.scanId().equals(scanId)).toList();
            return reviews.size() >= IntakeFleet.FIELDS.size() ? Optional.of(reviews) : Optional.empty();
        });
    }

    /** A test fleet: the peers and the bound agents, closed together. */
    private static final class Fleet implements AutoCloseable {
        private final int seedPort = freePortUnchecked();
        private final List<Peer> peers = new ArrayList<>();
        private final List<AutoCloseable> agents = new ArrayList<>();

        /** Starts a peer; the first one is the seed the others dial. */
        Peer peer(String name) throws Exception {
            Peer peer = peers.isEmpty() ? IntakeFleet.startPeer(name, seedPort, 0)
                    : IntakeFleet.startPeer(name, freePort(), seedPort);
            peers.add(peer);
            return peer;
        }

        /** Waits until every peer knows every other: what a fixed 1.5 s sleep stood for. */
        void formed() {
            FleetWaits.formed("intake.fleet.formed", peers.stream().map(Peer::runtime).toList(),
                    peers.stream().map(p -> p.node().peerId()).toList());
        }

        <A extends AutoCloseable> A bound(A agent) {
            agents.add(agent);
            return agent;
        }

        /** Stops one peer now, as a crash would; the fleet no longer closes it. */
        void kill(Peer peer, AutoCloseable binding) throws Exception {
            binding.close();
            peers.remove(peer);
            peer.close();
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

        private static int freePortUnchecked() {
            try {
                return freePort();
            } catch (java.io.IOException e) {
                throw new java.io.UncheckedIOException(e);
            }
        }
    }

    /**
     * The evidence-as-ballots quorum counts one vote per authenticated member,
     * not one per name an extraction declares (the shape of QA4 A4-7). Written
     * fails-first: before the fix a single rogue extractor writing a wrong value
     * under two invented names reached the quorum of two alone and the wrong
     * value was approved; now it counts once and the careful reader's dissent
     * keeps the field out of the filing.
     */
    @Test
    @Timeout(120)
    void aRogueExtractorWritingUnderTwoNamesCountsOnce() throws Exception {
        int seedPort = freePort();
        Peer coordinator = IntakeFleet.startPeer("coordinator", seedPort, 0);
        Peer careful = IntakeFleet.startPeer("extract-careful", freePort(), seedPort);
        Peer rogue = IntakeFleet.startPeer("extract-rogue", freePort(), seedPort);
        Peer adjudicator = IntakeFleet.startPeer("adjudicator", freePort(), seedPort);
        List<Peer> fleet = List.of(coordinator, careful, rogue, adjudicator);
        List<AutoCloseable> agents = new ArrayList<>();
        try {
            agents.add(IntakeFleet.runExtractor(careful, 90));
            // A short review wait: the review items are the positive marker the absence check below waits on.
            agents.add(IntakeFleet.runAdjudicator(adjudicator, 2, 55, 3, Duration.ofSeconds(3)));
            FleetWaits.formed("intake.fleet.formed", fleet.stream().map(Peer::runtime).toList(),
                    fleet.stream().map(p -> p.node().peerId()).toList());
            coordinator.intake().write(IntakeFleet.scan("scan-r", "TP-44444", "$1,000", 30),
                    Lease.of(Duration.ofHours(2)));
            // The rogue "reads" the amount wrong, twice, as two different extractors.
            for (String alias : List.of("ghost-1", "ghost-2")) {
                rogue.intake().write(new IntakeFleet.Extraction("scan-r", "amount", "$9,000",
                        alias, 95), Lease.of(Duration.ofHours(1)));
            }
            // The adjudicator decides each field once: the review items it writes when the wait is over are its
            // final word on the scan, so once both are there no approval can follow (was a fixed 4 s sleep).
            List<ReviewItem> reviewed = awaitReviews(adjudicator, "scan-r", Duration.ofSeconds(30));
            assertThat(reviewed).extracting(ReviewItem::field).containsExactlyInAnyOrder("taxpayerId", "amount");
            List<ApprovedField> approved = adjudicator.intake()
                    .readAll(Template.of(ApprovedField.class), 100);
            assertThat(approved).filteredOn(f -> f.field().equals("amount"))
                    .as("two names from one member are one vote; no quorum for the wrong value")
                    .isEmpty();
            // The taxpayer id, read correctly by the careful extractor alone, is not
            // approved either: one honest vote is below the quorum of two.
            assertThat(approved).isEmpty();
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

    /**
     * With one of the three expected extractors down, a scan that the two live readers
     * cannot settle still reaches a person: not at once, since the adjudicator waits for
     * the third reader, but after {@link IntakeFleet#REVIEW_WAIT}. Before this rule such
     * a scan got neither an approval nor a review item, because the review branch fired
     * only when all three extractors had answered. The cheap extractor's binding and peer
     * close before the scans arrive, as in the guide's recorded dead-extractor run.
     */
    @Test
    @Timeout(120)
    void aScanWithAnExtractorDownStillEndsInHumanReviewAfterTheWait() throws Exception {
        try (Fleet fleet = new Fleet()) {
            Peer coordinator = fleet.peer("coordinator");
            Peer careful = fleet.peer("extract-careful");
            Peer fast = fleet.peer("extract-fast");
            Peer cheap = fleet.peer("extract-cheap");
            Peer adjudicator = fleet.peer("adjudicator");
            Peer auditor = fleet.peer("auditor");
            fleet.bound(IntakeFleet.runExtractor(careful, 90));
            fleet.bound(IntakeFleet.runExtractor(fast, 70));
            AutoCloseable cheapBinding = IntakeFleet.runExtractor(cheap, 40);
            fleet.bound(IntakeFleet.runAdjudicator(adjudicator, 2, 55, 3));
            fleet.bound(IntakeFleet.runAuditor(auditor, IntakeFleet.adjudicatorId(adjudicator)));
            fleet.formed();
            fleet.kill(cheap, cheapBinding);

            long written = System.nanoTime();
            coordinator.intake().write(IntakeFleet.scan("scan-a", "TP-11111", "$4,200", 30),
                    Lease.of(Duration.ofHours(2)));
            coordinator.intake().write(IntakeFleet.scan("scan-b", "TP-22222", "$18,750", 60),
                    Lease.of(Duration.ofHours(2)));
            coordinator.intake().write(IntakeFleet.scan("scan-c", "TP-33333", "$903,010", 98),
                    Lease.of(Duration.ofHours(2)));

            // The two live readers agree on scan-a and scan-b, so those file without the third.
            List<Filing> filings = awaitFilings(auditor, 2, Duration.ofSeconds(60));
            assertThat(filings).extracting(Filing::scanId).containsExactlyInAnyOrder("scan-a", "scan-b");
            List<String> live = List.of(careful, fast).stream()
                    .map(p -> p.node().identity().agent("extractor").encoded()).toList();
            assertThat(filings).allSatisfy(f ->
                    assertThat(f.contributingExtractors()).containsExactlyInAnyOrderElementsOf(live));

            // The two live readers misread scan-c alike at a mean confidence of 36, below the
            // threshold of 55, and only two of three expected extractors have answered. The
            // adjudicator keeps waiting for the third until REVIEW_WAIT has passed.
            List<ReviewItem> reviews = awaitReviews(adjudicator, "scan-c",
                    IntakeFleet.REVIEW_WAIT.plusSeconds(30));
            Duration waited = Duration.ofNanos(System.nanoTime() - written);
            // fm: (c-wall) the lower bound stays hard; the wait itself is recorded
            Measure.record("intake.review.after-wait", Unit.MS, Direction.LOWER, waited.toMillis());
            assertThat(reviews).extracting(ReviewItem::field)
                    .containsExactlyInAnyOrder("taxpayerId", "amount");
            assertThat(waited).as("the review item waits for the third extractor")
                    .isGreaterThanOrEqualTo(IntakeFleet.REVIEW_WAIT);
            assertThat(reviews).allSatisfy(r -> assertThat(r.reason())
                    .isEqualTo("2/2 agreed, confidence 36, 2 of 3 extractors answered within 10 s"));

            // No approval and no filing for scan-c, read fresh.
            assertThat(auditor.intake().readAll(Template.of(ApprovedField.class), 100))
                    .extracting(ApprovedField::scanId).doesNotContain("scan-c");
            assertThat(auditor.intake().readAll(Template.of(Filing.class), 100))
                    .extracting(Filing::scanId).doesNotContain("scan-c");
        }
    }

    /**
     * A scan that no extractor answers has no extraction to cue the adjudicator, so the
     * scan itself starts the review clock: both fields reach a person with an empty guess.
     * A short wait keeps the test quick.
     */
    @Test
    @Timeout(120)
    void aScanNobodyReadsStillEndsInHumanReview() throws Exception {
        try (Fleet fleet = new Fleet()) {
            Peer coordinator = fleet.peer("coordinator");
            Peer adjudicator = fleet.peer("adjudicator");
            fleet.bound(IntakeFleet.runAdjudicator(adjudicator, 2, 55, 3, Duration.ofSeconds(2)));
            fleet.formed();
            coordinator.intake().write(IntakeFleet.scan("scan-n", "TP-66666", "$600", 30),
                    Lease.of(Duration.ofHours(2)));

            List<ReviewItem> reviews = awaitReviews(adjudicator, "scan-n", Duration.ofSeconds(30));
            assertThat(reviews).extracting(ReviewItem::field)
                    .containsExactlyInAnyOrder("taxpayerId", "amount");
            assertThat(reviews).allSatisfy(r -> {
                assertThat(r.reason()).isEqualTo(
                        "0/0 agreed, confidence 0, 0 of 3 extractors answered within 2 s");
                assertThat(r.bestGuess()).isEmpty();
            });
        }
    }

    /**
     * The auditor files only from approvals the adjudicator issued. A forger on another
     * peer writes approvals for the scan the adjudicator sent to review, with the values
     * the readers agreed on and with {@code decidedBy} naming the adjudicator, so the
     * evidence behind them is real. Before the check the auditor read approvals with
     * {@code readAll}, filed scan-c on the strength of them and skipped the human.
     */
    @Test
    @Timeout(120)
    void theAuditorFilesOnlyFromApprovalsTheAdjudicatorIssued() throws Exception {
        try (Fleet fleet = new Fleet()) {
            Peer coordinator = fleet.peer("coordinator");
            Peer careful = fleet.peer("extract-careful");
            Peer fast = fleet.peer("extract-fast");
            Peer adjudicator = fleet.peer("adjudicator");
            Peer auditor = fleet.peer("auditor");
            Peer forger = fleet.peer("forger");
            AgentId adjudicatorId = IntakeFleet.adjudicatorId(adjudicator);
            fleet.bound(IntakeFleet.runExtractor(careful, 90));
            fleet.bound(IntakeFleet.runExtractor(fast, 70));
            fleet.bound(IntakeFleet.runAdjudicator(adjudicator, 2, 55, 2));
            fleet.bound(IntakeFleet.runAuditor(auditor, adjudicatorId));
            fleet.formed();
            coordinator.intake().write(IntakeFleet.scan("scan-a", "TP-11111", "$4,200", 30),
                    Lease.of(Duration.ofHours(2)));
            coordinator.intake().write(IntakeFleet.scan("scan-c", "TP-33333", "$903,010", 98),
                    Lease.of(Duration.ofHours(2)));

            // The genuine adjudicator files scan-a and sends scan-c to a person.
            assertThat(awaitFilings(auditor, 1, Duration.ofSeconds(60)))
                    .extracting(Filing::scanId).containsExactly("scan-a");
            List<ReviewItem> reviews = awaitReviews(adjudicator, "scan-c", Duration.ofSeconds(30));
            assertThat(reviews).hasSize(2);

            // The forger approves what the readers misread. The approvals are real entries on every
            // replica, but their issuer is the forger, so the auditor must not file from them.
            for (ReviewItem review : reviews) {
                forger.intake().write(new ApprovedField("scan-c", review.field(), review.bestGuess(),
                        2, 99, adjudicatorId.encoded()), Lease.of(Duration.ofHours(1)));
            }
            assertThat(awaitIssued(auditor, ApprovedField.class, 4, Duration.ofSeconds(30)))
                    .as("the forged approvals reached the auditor's replica")
                    .filteredOn(a -> a.issuer().localName().equals("forger")).hasSize(2);
            // A marker after the forged cues (was a fixed 4 s sleep): a genuine scan written now is extracted,
            // adjudicated and filed, seconds of work that begin after the forged approvals were on the auditor's
            // replica. Once its filing is there the forged cues have long been delivered; scan-c is still unfiled.
            coordinator.intake().write(IntakeFleet.scan("scan-e", "TP-55555", "$5,500", 30),
                    Lease.of(Duration.ofHours(2)));
            assertThat(awaitFilings(auditor, 2, Duration.ofSeconds(60)))
                    .extracting(Filing::scanId).containsExactlyInAnyOrder("scan-a", "scan-e");
            assertThat(auditor.intake().readAll(Template.of(Filing.class), 100))
                    .extracting(Filing::scanId).doesNotContain("scan-c");
        }
    }

    /**
     * The filing lists only the extractors that agreed with the filed values. A dissenter's
     * wrong readings are on every replica before the scan arrives, so they are on file when
     * the auditor writes the filing, and the filing still leaves the dissenter out. Before,
     * it listed every issuer of an extraction on file for the scan.
     */
    @Test
    @Timeout(120)
    void aFilingListsOnlyTheExtractorsThatAgreed() throws Exception {
        try (Fleet fleet = new Fleet()) {
            Peer coordinator = fleet.peer("coordinator");
            Peer careful = fleet.peer("extract-careful");
            Peer fast = fleet.peer("extract-fast");
            Peer dissenter = fleet.peer("extract-dissenter");
            Peer adjudicator = fleet.peer("adjudicator");
            Peer auditor = fleet.peer("auditor");
            fleet.bound(IntakeFleet.runExtractor(careful, 90));
            fleet.bound(IntakeFleet.runExtractor(fast, 70));
            fleet.bound(IntakeFleet.runAdjudicator(adjudicator, 2, 55, 3));
            fleet.bound(IntakeFleet.runAuditor(auditor, IntakeFleet.adjudicatorId(adjudicator)));
            fleet.formed();
            for (String field : IntakeFleet.FIELDS) {
                dissenter.intake().write(new Extraction("scan-d", field, "not-the-value",
                        "extract-dissenter", 50), Lease.of(Duration.ofHours(1)));
            }
            assertThat(awaitIssued(auditor, Extraction.class, 2, Duration.ofSeconds(30)))
                    .as("the dissent is on the auditor's replica before the scan is written").hasSize(2);
            coordinator.intake().write(IntakeFleet.scan("scan-d", "TP-77777", "$7,700", 30),
                    Lease.of(Duration.ofHours(2)));

            List<Filing> filings = awaitFilings(auditor, 1, Duration.ofSeconds(60));
            assertThat(filings).hasSize(1);
            Filing filing = filings.get(0);
            assertThat(filing.fields()).containsEntry("taxpayerId", "TP-77777")
                    .containsEntry("amount", "$7,700");
            assertThat(filing.contributingExtractors()).containsExactlyInAnyOrder(
                    careful.node().identity().agent("extractor").encoded(),
                    fast.node().identity().agent("extractor").encoded());
            assertThat(filing.contributingExtractors())
                    .doesNotContain(dissenter.node().identity().agent("extract-dissenter").encoded());
        }
    }
}
