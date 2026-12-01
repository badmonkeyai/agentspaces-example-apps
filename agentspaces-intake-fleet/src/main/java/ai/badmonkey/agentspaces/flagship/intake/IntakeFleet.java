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

import ai.badmonkey.agentspaces.agent.AgentSpaces;
import ai.badmonkey.agentspaces.agent.annotation.AgentSpec;
import ai.badmonkey.agentspaces.agent.annotation.SpaceNotify;
import ai.badmonkey.agentspaces.agent.annotation.SpaceRef;
import ai.badmonkey.agentspaces.api.ad.GroupAdvertisement;
import ai.badmonkey.agentspaces.api.ad.PeerAdvertisement;
import ai.badmonkey.agentspaces.api.space.ConflictStrategyType;
import ai.badmonkey.agentspaces.api.space.Lease;
import ai.badmonkey.agentspaces.api.space.Space;
import ai.badmonkey.agentspaces.api.space.Template;
import ai.badmonkey.agentspaces.common.codec.CborCodec;
import ai.badmonkey.agentspaces.common.id.AgentId;
import ai.badmonkey.agentspaces.common.id.GroupId;
import ai.badmonkey.agentspaces.identity.PeerIdentity;
import ai.badmonkey.agentspaces.peering.blocks.BlockExchange;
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
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.TreeMap;
import java.util.TreeSet;
import java.util.concurrent.ConcurrentHashMap;

import static ai.badmonkey.agentspaces.api.space.Matchers.eq;

/**
 * The document intake fleet: unstructured documents to compliance on a
 * peer-to-peer agent fleet, with a signed provenance chain a regulator can walk
 * from a scan's content hash to the filed paperwork.
 *
 * <p>The pipeline is service choreography over one replicated, content-addressed
 * space, and every stage is a signed, leased entry:
 *
 * <ol>
 *   <li><b>Intake.</b> Scans land as {@link Scan} entries; the page image is
 *       larger than the inline limit, so the space stores the encoded record as
 *       a block named by its hash (CID) and replicates only the signed
 *       reference, the entry's {@code payloadRef}. That name covers the encoded
 *       record, so it differs from the CID of the image alone, which is the one
 *       the filing records, the head of the provenance chain.</li>
 *   <li><b>Extraction.</b> Several {@link #runExtractor extractor agents} watch
 *       every scan and each read its fields independently, writing an
 *       {@link Extraction} per field with a confidence. Extractors never take
 *       the scan, so they all work the same difficult document in parallel; the
 *       signed extractions are the ballots.</li>
 *   <li><b>Adjudication.</b> The {@link #runAdjudicator adjudicator} tallies the
 *       extractions per field: a value with a quorum of agreeing extractors and
 *       sufficient confidence becomes an {@link ApprovedField}; anything short
 *       of that becomes a {@link ReviewItem} routed to a human, once every
 *       expected extractor has answered or, failing that, once
 *       {@link #REVIEW_WAIT} has passed since the adjudicator first heard of the
 *       scan. This is a quorum vote whose ballots are the signed evidence
 *       itself.</li>
 *   <li><b>Compliance.</b> The {@link #runAuditor auditor} assembles a
 *       {@link Filing} once every field of a scan is approved by the
 *       adjudicator, recording the scan's content hash, the extractors that
 *       agreed with the filed values, and the field values, all under its own
 *       signature.</li>
 * </ol>
 *
 * <p>Leases govern how long PII-bearing scans stay visible; a crashed extractor
 * simply stops contributing, and what it already wrote stays until its lease
 * lapses. The fleet publishes no agent cards on purpose (see
 * {@code startPeer}): the agents find each other by entry type. The default
 * block store and the agents' dedupe sets are in memory. Everything here runs
 * on the shipped AgentSpaces libraries; there is no orchestrator and no central
 * broker.
 */
public final class IntakeFleet {

    /** The fields every filing needs read off a scan. */
    public static final List<String> FIELDS = List.of("taxpayerId", "amount");

    /**
     * A scanned document. {@code image} stands in for the page bitmap and is
     * deliberately larger than the inline payload limit, so the space
     * content-addresses it; {@code difficulty} models how smudged the scan is.
     *
     * <p>Two names for the same scan exist, and they differ. The space names the
     * block it stores by the hash of the <em>encoded record</em> (the image plus
     * {@code scanId}, {@code truth} and {@code difficulty}) and carries that name
     * in the entry's {@code payloadRef}. The {@link Filing} carries the hash of the
     * <em>image alone</em>, which anyone holding the scan can recompute.
     *
     * @param scanId        the document id
     * @param truth         the correct field values (what a perfect read yields)
     * @param difficulty    0 (clean) to 100 (barely legible)
     * @param image         the page image bytes (content-addressed)
     */
    public record Scan(String scanId, Map<String, String> truth, int difficulty,
                       byte[] image) {
    }

    /** One extractor's read of one field of a scan, with its confidence. */
    public record Extraction(String scanId, String field, String value,
                             String extractor, int confidence) {
    }

    /** A field the fleet agreed on: a quorum of extractors read the same value. */
    public record ApprovedField(String scanId, String field, String value,
                                int votes, int confidence, String decidedBy) {
    }

    /** A field that could not be agreed: routed to a human review queue. */
    public record ReviewItem(String scanId, String field, String reason,
                             String bestGuess, int confidence) {
    }

    /**
     * The compliance filing, with the provenance chain that backs it:
     * {@code scanContentHash} is the CID of the scan's image alone (not the
     * {@code payloadRef} of the Scan entry, which names the encoded record), and
     * {@code contributingExtractors} lists the authenticated agent ids of the
     * extractors whose extraction agreed with a filed value.
     */
    public record Filing(String scanId, Map<String, String> fields, String scanContentHash,
                         List<String> contributingExtractors, long filedAtMillis) {
    }

    /** One assembled peer: the fabric node, the shared intake space, and the facade its agents bind through. */
    public record Peer(String name, PeerNode node, GroupRuntime runtime,
                       ReplicatedSpace intake, AgentSpaces spaces, AgentSpaces.GroupContext group) {

        /** Shuts the peer down. */
        public void close() {
            group.binder().close();
            intake.close();
            node.close();
        }
    }

    /** The one space every agent in the fleet shares. */
    public static final String INTAKE = "intake";

    /** The adjudicator's agent name; the auditor accepts approvals only from this agent. */
    public static final String ADJUDICATOR = "adjudicator";

    /** How long a silent peer stays in the group's membership view (SWIM, {@code GroupMembership.Config}). */
    private static final Duration MEMBER_TTL = Duration.ofSeconds(10);

    /**
     * How long the adjudicator waits for every expected extractor before it sends
     * a scan's open fields to a person. It is the group's member TTL, the same 10 s
     * the auditor already allows for a scan's block: an extraction takes
     * milliseconds, so an extractor that has not answered by then is down, and by
     * then the membership view has dropped a dead one. The clock starts when the
     * adjudicator first hears of a scan, from the {@link Scan} or from its first
     * {@link Extraction}, whichever arrives first.
     */
    public static final Duration REVIEW_WAIT = MEMBER_TTL;

    /** How long the auditor waits for the scan block and for the extractions behind an approval to reach its replica. */
    private static final Duration READ_WAIT = Duration.ofSeconds(10);

    private static final String HOST = "127.0.0.1";
    /** Big enough to exceed the 64 KiB inline limit so scans are content-addressed. */
    private static final int IMAGE_BYTES = 80 * 1024;

    private IntakeFleet() {
    }

    /** The intake group. */
    public static GroupAdvertisement group() {
        GroupId groupId = GroupId.fromFounding(
                "intake-fleet-v1".getBytes(StandardCharsets.UTF_8));
        return new GroupAdvertisement("aspace://" + groupId.value(),
                PeerIdentity.generate().peerId(), groupId, Instant.EPOCH,
                Duration.ofDays(365), "intake-fleet",
                GroupAdvertisement.MembershipPolicy.OPEN, ConflictStrategyType.LEASE_RACE,
                GroupAdvertisement.GossipParameters.defaults());
    }

    /**
     * Assembles one peer with a content-addressed intake space.
     *
     * @param name     the agent name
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
                new GroupMembership.Config(MEMBER_TTL, Duration.ofSeconds(2), 2),
                seeds);
        // The provenance chain is only as good as its attribution: every agent
        // here signs with a key of its own that its peer certifies (SPEC §4.2), so
        // extractions, approvals, and filings read as AGENT_ATTESTED everywhere.
        ReplicatedSpace intake = ReplicatedSpace.builder(runtime, "intake", identity, name)
                .writer(identity.renewingSubordinate(name, java.time.Duration.ofHours(24), java.time.InstantSource.system()))
                .settleWindow(Duration.ofMillis(150))
                // The default block store is in memory (512 MiB quota): a scan's block
                // lives as long as the process and the quota allow, whatever the
                // entry's lease says.
                .blocks(new BlockExchange(runtime, CborCodec.defaultCodec()))
                .build();
        // The agents are annotated POJOs bound through the facade; with the
        // subordinate identity factory each one signs with a certified key of its
        // own and its @SpaceRef is a per-agent view of the one replica. The last
        // argument, the discovery service, is null on purpose: this fleet publishes
        // no agent cards, because its agents are cued by entry type and never look
        // each other up. Pass a DiscoveryService here to publish cards.
        AgentSpaces spaces = new AgentSpaces(identity, InstantSource.system(),
                agentName -> identity.renewingSubordinate(agentName, java.time.Duration.ofHours(24), java.time.InstantSource.system()));
        AgentSpaces.GroupContext group = spaces.register("intake-fleet", runtime.id(), runtime, null);
        group.space(INTAKE, intake);
        node.startTicking(Duration.ofMillis(250));
        return new Peer(name, node, runtime, intake, spaces, group);
    }

    /** Builds a scan whose image exceeds the inline limit (so it is content-addressed). */
    public static Scan scan(String scanId, String taxpayerId, String amount, int difficulty) {
        byte[] image = new byte[IMAGE_BYTES];
        // Fill deterministically from the id so the content hash is stable per scan.
        byte[] seed = (scanId + taxpayerId + amount).getBytes(StandardCharsets.UTF_8);
        for (int i = 0; i < image.length; i++) {
            image[i] = seed[i % seed.length];
        }
        return new Scan(scanId, Map.of("taxpayerId", taxpayerId, "amount", amount),
                difficulty, image);
    }

    /**
     * An extractor: its cue is a {@link Scan} landing in the space, delivered by
     * the binder once the content-addressed image is local and once per entry,
     * and its output is one {@link Extraction} per field.
     */
    @AgentSpec(name = "extractor", description = "Reads fields off a scanned document",
            goals = {"extract"})
    public static final class Extractor {
        private final String label;
        private final int skill;
        @SpaceRef(INTAKE)
        Space intake;

        public Extractor(String label, int skill) {
            this.label = label;
            this.skill = skill;
        }

        @SpaceNotify(space = INTAKE, lease = "1h")
        public void extract(Scan doc) {
            for (String field : FIELDS) {
                boolean legible = skill >= doc.difficulty();
                String value = legible ? doc.truth().get(field)
                        : misread(doc.truth().get(field), label);
                int confidence = legible
                        ? Math.min(99, 60 + (skill - doc.difficulty()) / 2)
                        : Math.max(10, 45 - (doc.difficulty() - skill) / 2);
                intake.write(new Extraction(doc.scanId(), field, value, label, confidence),
                        Lease.of(Duration.ofHours(1)));
            }
        }
    }

    /**
     * Binds an extractor on a peer.
     *
     * @param peer  the extractor's peer
     * @param skill how legible a scan must be (its difficulty) for this reader
     * @return the binding; close it to stop the extractor
     */
    public static AutoCloseable runExtractor(Peer peer, int skill) {
        return peer.group().bind(new Extractor(peer.name(), skill));
    }

    private static String misread(String truth, String worker) {
        if (truth.isEmpty()) {
            return "?";
        }
        char[] chars = truth.toCharArray();
        int at = Math.abs(worker.hashCode()) % chars.length;
        chars[at] = chars[at] == '0' ? '8' : '0';
        return new String(chars);
    }

    /**
     * The first extraction each issuing peer wrote for one field of a scan: the
     * evidence-as-ballots rule (SPEC §8). A ballot's voter is the entry's
     * authenticated issuer, never a field the entry declares about itself, and one
     * member is one vote, counted per issuing peer, exactly as the vote capability
     * counts at PEER granularity. An extractor that wrote the same value twice, or
     * under two invented names, still counts once.
     */
    private static Map<String, Space.Issued<Extraction>> ballots(Space intake, String scanId, String field) {
        Map<String, Space.Issued<Extraction>> firstPerMember = new LinkedHashMap<>();
        for (Space.Issued<Extraction> e : intake.readAllIssued(
                Template.of(Extraction.class).where("scanId", eq(scanId)), 1000)) {
            if (e.entry().field().equals(field)) {
                firstPerMember.putIfAbsent(e.issuer().peer().value(), e);
            }
        }
        return firstPerMember;
    }

    /**
     * The adjudicator: its cues are any {@link Extraction} and any {@link Scan}.
     * When a field has a quorum of agreeing <em>members</em> at sufficient
     * confidence it writes an {@link ApprovedField}. When every expected extractor
     * has weighed in without one, or {@code reviewWait} has passed since it first
     * heard of the scan with fewer answers than that, it routes the field to a
     * human as a {@link ReviewItem}. The wait is what lets a scan with an extractor
     * down, or with no extractor at all, still end in front of a person.
     */
    @AgentSpec(name = ADJUDICATOR, description = "Approves fields a quorum of extractors agree on",
            goals = {"adjudicate"})
    public static final class Adjudicator implements AutoCloseable {
        private final int quorum;
        private final int confidenceThreshold;
        private final int expectedExtractors;
        private final Duration reviewWait;
        private final Set<String> decided = ConcurrentHashMap.newKeySet();
        /** One sleeping review clock per scan, started when the scan is first heard of. */
        private final Map<String, Thread> clocks = new ConcurrentHashMap<>();
        @SpaceRef(INTAKE)
        Space intake;

        public Adjudicator(int quorum, int confidenceThreshold, int expectedExtractors,
                           Duration reviewWait) {
            this.quorum = quorum;
            this.confidenceThreshold = confidenceThreshold;
            this.expectedExtractors = expectedExtractors;
            this.reviewWait = Objects.requireNonNull(reviewWait, "reviewWait");
        }

        /** Starts the scan's review clock when the scan itself reaches this peer. */
        @SpaceNotify(space = INTAKE, lease = "1d")
        public void onScan(Scan doc) {
            startClock(doc.scanId());
        }

        @SpaceNotify(space = INTAKE, lease = "1d")
        public void onExtraction(Extraction cue) {
            startClock(cue.scanId());
            settle(cue.scanId(), cue.field(), false);
        }

        /** Stops the review clocks; the bound agent itself is closed through its binding. */
        @Override
        public void close() {
            clocks.values().forEach(Thread::interrupt);
        }

        private void startClock(String scanId) {
            clocks.computeIfAbsent(scanId, id -> Thread.ofVirtual().name("review-clock-" + id).start(() -> {
                try {
                    Thread.sleep(reviewWait);
                } catch (InterruptedException closed) {
                    return;
                }
                // The wait is over: whatever is still open goes to a person.
                try {
                    for (String field : FIELDS) {
                        settle(id, field, true);
                    }
                } catch (RuntimeException e) {
                    System.getLogger(IntakeFleet.class.getName()).log(System.Logger.Level.WARNING,
                            "review clock for " + id + " failed", e);
                }
            }));
        }

        /**
         * Counts the ballots for one field of a scan and writes the outcome, once
         * per field ({@code decided}): an approval when a quorum agrees at enough
         * confidence, a review item when the field is not approvable and either
         * every expected extractor has answered or {@code waitOver} says no more are
         * coming.
         */
        private void settle(String scanId, String field, boolean waitOver) {
            String key = scanId + "/" + field;
            if (decided.contains(key)) {
                return;
            }
            Map<String, Space.Issued<Extraction>> ballots = ballots(intake, scanId, field);
            Map<String, List<Space.Issued<Extraction>>> byValue = new LinkedHashMap<>();
            for (Space.Issued<Extraction> e : ballots.values()) {
                byValue.computeIfAbsent(e.entry().value(), v -> new ArrayList<>()).add(e);
            }
            Map.Entry<String, List<Space.Issued<Extraction>>> best = byValue.entrySet().stream()
                    .max(Comparator.comparingInt(en -> en.getValue().size()))
                    .orElse(null);
            int votes = best == null ? 0 : best.getValue().size();
            int meanConfidence = best == null ? 0 : (int) best.getValue().stream()
                    .mapToInt(e -> e.entry().confidence()).average().orElse(0);
            String guess = best == null ? "" : best.getKey();
            int answered = ballots.size();
            if (votes >= quorum && meanConfidence >= confidenceThreshold) {
                if (decided.add(key)) {
                    intake.write(new ApprovedField(scanId, field, guess,
                            votes, meanConfidence, intake.writer().orElseThrow().encoded()),
                            Lease.of(Duration.ofHours(6)));
                }
            } else if (answered >= expectedExtractors || waitOver) {
                // Every extractor has weighed in and none reached quorum agreement
                // (or agreement is too weak), or the wait for the rest is over: a
                // human decides.
                if (decided.add(key)) {
                    String reason = votes + "/" + answered + " agreed, confidence " + meanConfidence;
                    if (answered < expectedExtractors) {
                        reason += ", " + answered + " of " + expectedExtractors
                                + " extractors answered within " + seconds(reviewWait);
                    }
                    intake.write(new ReviewItem(scanId, field, reason, guess, meanConfidence),
                            Lease.of(Duration.ofHours(6)));
                }
            }
        }
    }

    private static String seconds(Duration d) {
        return d.toMillis() % 1000 == 0 ? d.toSeconds() + " s" : d.toMillis() + " ms";
    }

    /**
     * Binds the adjudicator on a peer, waiting {@link #REVIEW_WAIT} for the extractors.
     *
     * @param peer                the adjudicator's peer
     * @param quorum              agreeing members needed to approve a field
     * @param confidenceThreshold the mean confidence those members must reach
     * @param expectedExtractors  the extractor count that means "everyone has answered"
     * @return the binding; close it to stop the adjudicator
     */
    public static AutoCloseable runAdjudicator(Peer peer, int quorum,
                                               int confidenceThreshold, int expectedExtractors) {
        return runAdjudicator(peer, quorum, confidenceThreshold, expectedExtractors, REVIEW_WAIT);
    }

    /**
     * Binds the adjudicator on a peer with an explicit review wait.
     *
     * @param peer                the adjudicator's peer
     * @param quorum              agreeing members needed to approve a field
     * @param confidenceThreshold the mean confidence those members must reach
     * @param expectedExtractors  the extractor count that means "everyone has answered"
     * @param reviewWait          how long after first hearing of a scan to wait for the rest
     *                            before the scan's open fields go to a person
     * @return the binding; close it to stop the adjudicator and its review clocks
     */
    public static AutoCloseable runAdjudicator(Peer peer, int quorum, int confidenceThreshold,
                                               int expectedExtractors, Duration reviewWait) {
        Adjudicator adjudicator = new Adjudicator(quorum, confidenceThreshold, expectedExtractors,
                reviewWait);
        AgentSpaces.GroupContext group = peer.group();
        var binding = group.bind(adjudicator);
        return () -> {
            adjudicator.close();
            binding.close();
        };
    }

    /**
     * The id the adjudicator on a peer signs under: the peer's id and the agent name.
     *
     * @param peer the adjudicator's peer
     * @return the agent id the auditor should accept approvals from
     */
    public static AgentId adjudicatorId(Peer peer) {
        return peer.node().identity().agent(ADJUDICATOR);
    }

    /**
     * The auditor: its cue is an {@link ApprovedField}; once every field of a scan
     * is approved <em>by the adjudicator</em> it writes the {@link Filing}, whose
     * provenance runs from the scan's content hash through the authenticated
     * extractors that agreed with the filed values.
     */
    @AgentSpec(name = "auditor", description = "Files a compliance record with its provenance",
            goals = {"file"})
    public static final class Auditor {
        private final AgentId adjudicator;
        private final Set<String> filed = ConcurrentHashMap.newKeySet();
        @SpaceRef(INTAKE)
        Space intake;

        /**
         * @param adjudicator the one agent whose approvals the auditor files from
         */
        public Auditor(AgentId adjudicator) {
            this.adjudicator = Objects.requireNonNull(adjudicator, "adjudicator");
        }

        @SpaceNotify(space = INTAKE, lease = "1d")
        public void onApproval(ApprovedField cue) {
            String scanId = cue.scanId();
            if (filed.contains(scanId)) {
                return;
            }
            // An approval counts only when the adjudicator issued it, and issued it
            // under its own certified key: the issuer is read from the entry's
            // signature (readAllIssued), never from decidedBy, a field the entry
            // declares about itself. Any other member's ApprovedField is ignored,
            // including the one that cued this method.
            Map<String, ApprovedField> approved = new TreeMap<>();
            for (Space.Issued<ApprovedField> a : intake.readAllIssued(
                    Template.of(ApprovedField.class).where("scanId", eq(scanId)), 100)) {
                if (a.issuer().equals(adjudicator)
                        && a.attestation() == Space.Attestation.AGENT_ATTESTED) {
                    approved.putIfAbsent(a.entry().field(), a.entry());
                }
            }
            if (!approved.keySet().containsAll(FIELDS)) {
                return; // not every field is approved yet
            }
            Map<String, String> fields = new TreeMap<>();
            approved.values().forEach(f -> fields.put(f.field(), f.value()));
            // The contributing extractors for the provenance record: the
            // authenticated issuers whose extraction agrees with a filed value, not
            // the names they declared, and not the dissenters. The approval says how
            // many extractors agreed (votes); the extractions travel separately from
            // the approval, so wait, up to READ_WAIT, until this replica shows that
            // many for every field, and then list the agreeing issuers it sees.
            Set<String> extractors = new TreeSet<>();
            long giveUp = System.nanoTime() + READ_WAIT.toNanos();
            while (true) {
                extractors.clear();
                boolean complete = true;
                for (ApprovedField field : approved.values()) {
                    int agreeing = 0;
                    for (Space.Issued<Extraction> e : ballots(intake, scanId, field.field()).values()) {
                        if (e.entry().value().equals(field.value())) {
                            extractors.add(e.issuer().encoded());
                            agreeing++;
                        }
                    }
                    complete &= agreeing >= field.votes();
                }
                if (complete || System.nanoTime() >= giveUp) {
                    break;
                }
                if (!pause(100)) {
                    return; // the binding closed while the auditor waited
                }
            }
            // A scan's image is over the inline limit, so the entry travels
            // content-addressed; the timed read waits for the block if it has not
            // landed here yet, rather than degrading the provenance to "unknown".
            // The hash is of the image alone: the Scan entry's payloadRef names the
            // encoded record, a different block, so the filing carries the one hash
            // anyone holding the scan can recompute.
            String contentHash = intake.read(
                            Template.of(Scan.class).where("scanId", eq(scanId)),
                            READ_WAIT)
                    .map(s -> BlockExchange.cidOf(s.image()))
                    .orElse("unknown");
            if (filed.add(scanId)) {
                intake.write(new Filing(scanId, fields, contentHash,
                        new ArrayList<>(extractors), System.currentTimeMillis()),
                        Lease.of(Duration.ofDays(7)));
            }
        }
    }

    /**
     * Binds the auditor on a peer.
     *
     * @param peer        the auditor's peer
     * @param adjudicator the agent whose approvals the auditor files from, see
     *                    {@link #adjudicatorId}
     * @return the binding; close it to stop the auditor
     */
    public static AutoCloseable runAuditor(Peer peer, AgentId adjudicator) {
        return peer.group().bind(new Auditor(adjudicator));
    }

    private static void sleep(long millis) {
        pause(millis);
    }

    /** Sleeps; returns false, with the interrupt flag restored, when the thread was interrupted. */
    private static boolean pause(long millis) {
        try {
            Thread.sleep(millis);
            return true;
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            return false;
        }
    }

    /**
     * Runs the fleet: an intake coordinator, three extractors of differing
     * skill, an adjudicator, and a compliance auditor, over TCP.
     *
     * @param args unused
     * @throws Exception on startup failure
     */
    public static void main(String[] args) throws Exception {
        System.out.println("intake-fleet: unstructured documents to compliance, "
                + "with a signed provenance chain\n");
        Peer coordinator = startPeer("coordinator", 7561, 0);
        Peer careful = startPeer("extract-careful", 7562, 7561);
        Peer fast = startPeer("extract-fast", 7563, 7561);
        Peer cheap = startPeer("extract-cheap", 7564, 7561);
        Peer adjudicator = startPeer("adjudicator", 7565, 7561);
        Peer auditor = startPeer("auditor", 7566, 7561);
        List<Peer> fleet = List.of(coordinator, careful, fast, cheap, adjudicator, auditor);
        List<AutoCloseable> agents = new ArrayList<>();
        try {
            agents.add(runExtractor(careful, 90));
            agents.add(runExtractor(fast, 70));
            agents.add(runExtractor(cheap, 40));
            agents.add(runAdjudicator(adjudicator, 2, 55, 3));
            agents.add(runAuditor(auditor, adjudicatorId(adjudicator)));
            sleep(1500);

            // Three documents: an easy one, a moderate one, and a barely-legible
            // one that should land in human review.
            coordinator.intake().write(scan("scan-1040-a", "TP-11111", "$4,200", 30),
                    Lease.of(Duration.ofHours(2)));
            coordinator.intake().write(scan("scan-1040-b", "TP-22222", "$18,750", 60),
                    Lease.of(Duration.ofHours(2)));
            coordinator.intake().write(scan("scan-1040-c", "TP-33333", "$903,010", 95),
                    Lease.of(Duration.ofHours(2)));
            System.out.println("3 scans intake (content-addressed); watching the pipeline:\n");

            for (int tick = 0; tick < 30; tick++) {
                int filings = auditor.intake().readAll(Template.of(Filing.class), 100).size();
                int reviews = adjudicator.intake().readAll(Template.of(ReviewItem.class), 100)
                        .size();
                System.out.printf("  extractions=%d approved=%d in-review=%d filed=%d%n",
                        coordinator.intake().readAll(Template.of(Extraction.class), 1000).size(),
                        coordinator.intake().readAll(Template.of(ApprovedField.class), 100).size(),
                        reviews, filings);
                if (filings >= 2 && reviews >= 1) {
                    break;
                }
                sleep(1000);
            }

            System.out.println("\n== filings (each a signed compliance record) ==");
            for (Filing filing : auditor.intake().readAll(Template.of(Filing.class), 100)) {
                System.out.printf("  %s  %s%n    provenance: scan CID %s, extractors %s%n",
                        filing.scanId(), filing.fields(),
                        filing.scanContentHash().substring(0,
                                Math.min(18, filing.scanContentHash().length())) + "…",
                        filing.contributingExtractors());
            }
            System.out.println("\n== routed to human review ==");
            for (ReviewItem item : adjudicator.intake().readAll(
                    Template.of(ReviewItem.class), 100)) {
                System.out.printf("  %s/%s  best-guess '%s'  (%s)%n",
                        item.scanId(), item.field(), item.bestGuess(), item.reason());
            }
            System.out.println("\nEvery filing traces to a content hash, signed extractions,");
            System.out.println("and a signed auditor decision: the work product is the audit trail.");
        } finally {
            agents.forEach(a -> {
                try {
                    a.close();
                } catch (Exception ignored) {
                    // best effort
                }
            });
            fleet.forEach(Peer::close);
        }
    }
}
