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

import ai.badmonkey.agentspaces.agent.AgentSpaces;
import ai.badmonkey.agentspaces.agent.annotation.AgentSpec;
import ai.badmonkey.agentspaces.agent.annotation.Ballot;
import ai.badmonkey.agentspaces.agent.annotation.OnDecision;
import ai.badmonkey.agentspaces.agent.annotation.SpaceNotify;
import ai.badmonkey.agentspaces.api.ad.GroupAdvertisement;
import ai.badmonkey.agentspaces.api.ad.PeerAdvertisement;
import ai.badmonkey.agentspaces.api.entry.EntryRecord;
import ai.badmonkey.agentspaces.api.space.ConflictStrategyType;
import ai.badmonkey.agentspaces.api.space.Lease;
import ai.badmonkey.agentspaces.api.space.Template;
import ai.badmonkey.agentspaces.api.spi.AgentIdentity;
import ai.badmonkey.agentspaces.api.spi.Authorizer;
import ai.badmonkey.agentspaces.capabilities.runtime.CapabilityRuntime;
import ai.badmonkey.agentspaces.capabilities.vote.VoteCapability;
import ai.badmonkey.agentspaces.discovery.AdCache;
import ai.badmonkey.agentspaces.discovery.DiscoveryService;
import ai.badmonkey.agentspaces.common.codec.CborCodec;
import ai.badmonkey.agentspaces.common.id.GroupId;
import ai.badmonkey.agentspaces.common.id.PeerId;
import ai.badmonkey.agentspaces.identity.PeerIdentity;
import ai.badmonkey.agentspaces.peering.blocks.BlockExchange;
import ai.badmonkey.agentspaces.peering.membership.GroupMembership;
import ai.badmonkey.agentspaces.peering.membership.MembershipAuthorizer;
import ai.badmonkey.agentspaces.peering.node.GroupRuntime;
import ai.badmonkey.agentspaces.peering.node.PeerNode;
import ai.badmonkey.agentspaces.peering.transport.TcpTransport;
import ai.badmonkey.agentspaces.space.replicated.ReplicatedSpace;

import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.stream.Collectors;

import static ai.badmonkey.agentspaces.api.space.Matchers.eq;

/**
 * The multi-disciplinary audit fleet: a release is audited by a panel of
 * discipline specialists — security, licensing, privacy — over a peer-to-peer
 * fabric with no central reviewer. Each specialist scans a content-addressed
 * artifact and raises findings in its own discipline; every finding is then
 * adjudicated by a <em>signed quorum vote of the whole panel</em>, so a finding
 * is confirmed only when a cross-disciplinary majority stands behind it; and a
 * lead auditor rolls the confirmed findings into a risk verdict.
 *
 * <p>The panel vote is the {@code aspace:cap/vote} capability in its canonical
 * QUORUM mode: each finding becomes a proposal, each specialist writes one
 * signed ballot, and the decision is recomputable by any member from the vote
 * space itself. The electorate is the three panelist peers, named by a
 * {@code VOTE} grant on every peer's authorizer, so a ballot from any other
 * peer is ignored at every tally. The artifact travels by content hash, so the
 * ballots and the artifact's content hash together are the audit trail: who
 * flagged what, who confirmed or dissented, and against exactly which bytes.
 *
 * <p>Cross-discipline trust is what makes the peer review real. A specialist
 * confirms a finding outside its own field only to the degree it trusts that
 * field's judgment; a privacy concern the licensing specialist discounts can
 * still carry on the strength of the security specialist backing it, while a
 * low-confidence finding only its own author believes is dismissed. No
 * dispatcher decides any of this — the trust-weighted ballots do.
 */
public final class AuditFleet {

    /** The disciplines on the panel; one specialist agent per discipline. */
    public static final List<String> DISCIPLINES = List.of("SECURITY", "LICENSING", "PRIVACY");
    /** The panel size, and so the quorum every adjudication vote must reach. */
    public static final int PANEL = DISCIPLINES.size();
    /** A trust-weighted confidence at or above this confirms a finding. */
    public static final int CONFIRM_THRESHOLD = 50;
    /** The two verdicts every finding is put to. */
    public static final List<String> VERDICTS = List.of("CONFIRMED", "DISMISSED");

    /**
     * The artifact under audit. {@code evidence} stands in for the release
     * bundle and is deliberately larger than the inline limit, so the space
     * stores the record as a block named by its CID, and that CID heads the audit
     * trail; {@code issues}
     * carries the planted problems each scanner will surface, keyed by finding
     * id with value {@code discipline|confidence|severity|summary}.
     *
     * @param targetId the artifact id
     * @param name     a human label
     * @param issues   the planted problems (findingId to encoded spec)
     * @param evidence the release bytes (content-addressed)
     */
    public record AuditTarget(String targetId, String name, Map<String, String> issues,
                              byte[] evidence) {
    }

    /** A concern a specialist raised in its discipline against the artifact. */
    public record Finding(String findingId, String targetId, String discipline,
                          int confidence, String severity, String summary, String raisedBy) {
    }

    /**
     * A finding the panel has adjudicated by signed quorum vote. {@code targetCid}
     * is the CID of the block that holds the {@link AuditTarget}, the same value
     * its audit entry carries as its payload reference.
     */
    public record AdjudicatedFinding(String findingId, String discipline, String severity,
                                     String verdict, int confirmVotes, int dismissVotes,
                                     String targetCid) {
    }

    /**
     * The lead auditor's rolled-up report over one target; {@code targetCid} is
     * the CID of the block that holds the {@link AuditTarget}, which the block
     * exchange can fetch and whose hash a reader can check.
     */
    public record AuditReport(String targetId, String targetCid, int confirmed,
                              int dismissed, String riskVerdict, List<String> confirmedFindings,
                              long assembledAtMillis, String assembledBy) {
    }

    /**
     * The panel's seats: one peer identity per discipline, generated before any
     * peer starts so that every peer can be configured with the same {@code VOTE}
     * grant. A deployed fleet loads these keys from files and lists the three peer
     * ids under {@code agentspaces.security.grants.vote}.
     *
     * @param seats the identity of each discipline's panelist peer
     */
    public record Panel(Map<String, PeerIdentity> seats) {

        /** Generates one identity for each of the {@link #DISCIPLINES}. */
        public static Panel generate() {
            Map<String, PeerIdentity> seats = new LinkedHashMap<>();
            DISCIPLINES.forEach(discipline -> seats.put(discipline, PeerIdentity.generate()));
            return new Panel(seats);
        }

        /** The peers whose ballots count: exactly the panelist peers. */
        public Set<PeerId> voters() {
            return seats.values().stream().map(PeerIdentity::peerId)
                    .collect(Collectors.toUnmodifiableSet());
        }

        /** A discipline's identity; a peer with no seat (the lead, or an outsider) gets a fresh one. */
        PeerIdentity identityFor(String discipline) {
            PeerIdentity seat = seats.get(discipline);
            return seat != null ? seat : PeerIdentity.generate();
        }
    }

    /** One assembled peer: the node, the record space, the vote machinery, and the facade the agents bind through. */
    public record Peer(String name, String discipline, PeerNode node, GroupRuntime runtime,
                       ReplicatedSpace audit, ReplicatedSpace votes, VoteCapability vote,
                       DiscoveryService discovery, CapabilityRuntime capabilities,
                       AgentSpaces facade, AgentSpaces.GroupContext group) {

        /**
         * Shuts the peer down: the agents first, then the capability and the spaces
         * they used, and the node last. The card refresh is due work on the node's loop,
         * so it ends with the node.
         */
        public void close() {
            facade.close();
            capabilities.close();
            votes.close();
            audit.close();
            node.close();
        }
    }

    /** The record space: targets, findings, adjudications, the report. */
    public static final String AUDIT = "audit";
    /** The vote space: proposals and ballots. */
    public static final String VOTES = "votes";

    private static final String HOST = "127.0.0.1";
    /** Big enough to exceed the 64 KiB inline limit so the artifact is content-addressed. */
    private static final int EVIDENCE_BYTES = 96 * 1024;

    private AuditFleet() {
    }

    /** The audit group. */
    public static GroupAdvertisement group() {
        GroupId groupId = GroupId.fromFounding(
                "audit-fleet-v1".getBytes(StandardCharsets.UTF_8));
        return new GroupAdvertisement("aspace://" + groupId.value(),
                PeerIdentity.generate().peerId(), groupId, Instant.EPOCH,
                Duration.ofDays(365), "audit-fleet",
                GroupAdvertisement.MembershipPolicy.OPEN, ConflictStrategyType.LEASE_RACE,
                GroupAdvertisement.GossipParameters.defaults());
    }

    /** How often a peer re-publishes its agent cards and its vote advertisement; both live 15 minutes. */
    static final Duration REFRESH_EVERY = Duration.ofMinutes(5);

    /**
     * Assembles one peer: a content-addressed {@code audit} space for the
     * artifact and the finding records, and a {@code votes} space carrying the
     * {@link VoteCapability}'s proposals and ballots. Every peer's vote capability
     * counts the ballots of the panel's three peers and no others.
     *
     * @param panel      the panel's seats; a peer whose discipline has no seat is not a voter
     * @param name       the agent name
     * @param discipline the agent's discipline (or {@code "LEAD"} for the lead)
     * @param port       the TCP port
     * @param seedPort   an existing member's port, or 0 for the first
     * @return the running peer
     * @throws Exception if the port cannot be bound
     */
    public static Peer startPeer(Panel panel, String name, String discipline, int port, int seedPort)
            throws Exception {
        return startPeer(panel, name, discipline, port, seedPort, REFRESH_EVERY);
    }

    /** {@link #startPeer(Panel, String, String, int, int)} with the card refresh period a test shortens. */
    static Peer startPeer(Panel panel, String name, String discipline, int port, int seedPort,
                          Duration refreshEvery) throws Exception {
        PeerIdentity identity = panel.identityFor(discipline);
        PeerNode node = PeerNode.builder(identity).build();
        node.listen(new TcpTransport(), HOST + ":" + port);
        List<PeerAdvertisement.Endpoint> seeds = seedPort == 0 ? List.of()
                : List.of(new PeerAdvertisement.Endpoint("tcp", HOST + ":" + seedPort, 0));
        // The core's membership defaults (SPEC §5.2, decision 17): a member judged at the 45 s floor, this
        // node's own keepalive inside 30 s for older judges; an explicit 30 s config would judge at 30 s.
        GroupRuntime runtime = node.joinGroup(group(), GroupMembership.Config.defaults(), seeds);
        // One time source for everything this peer builds over the node (srad/agentspaces-event-loop.md EL-C-06).
        ai.badmonkey.agentspaces.common.time.TimeSource clock = node.time();
        // An audit trail is only as good as its attribution, so each peer writes
        // its spaces as an agent of its own, named for the peer, with a key its
        // peer certifies (SPEC §4.2, QA4 A4-7): findings, adjudications, and
        // ballots read as AGENT_ATTESTED at every replica, not merely asserted by
        // the host peer. The scanner and panelist on one peer share that key.
        AgentIdentity agent = identity.renewingSubordinate(name,
                Duration.ofHours(24), clock);
        ReplicatedSpace audit = ReplicatedSpace.builder(runtime, "audit", identity, name)
                .writer(agent)
                .settleWindow(Duration.ofMillis(150))
                .blocks(new BlockExchange(runtime, CborCodec.defaultCodec()))
                .build();
        ReplicatedSpace votes = ReplicatedSpace.builder(runtime, "votes", identity, name)
                .writer(agent)
                .settleWindow(Duration.ofMillis(150))
                .build();
        // The electorate: a VOTE grant naming the three panelist peers. A ballot
        // counts only when its issuer's peer is granted here and is an admitted
        // member, and this peer's own capability refuses to cast one that would not.
        Authorizer electorate = new MembershipAuthorizer(runtime.membership(), identity.peerId(),
                Map.of(Authorizer.Operation.VOTE, panel.voters()));
        VoteCapability vote = new VoteCapability(votes, identity.agent(name), identity.peerId(),
                clock, VoteCapability.ANY_AUTHENTICATED_ISSUER, electorate);
        // Register the capability so the fleet can discover it (QA4 A4-3): an
        // unregistered capability is never advertised, so SPEC §8's find-then-use
        // pattern cannot work against it. Registering also puts it on the peer's
        // clock, which is the one clock this peer runs.
        DiscoveryService discovery = new DiscoveryService(runtime,
                new AdCache(CborCodec.defaultCodec(), clock),
                CborCodec.defaultCodec(), identity.peerId());
        CapabilityRuntime capabilities = new CapabilityRuntime(runtime, discovery, identity);
        capabilities.register(vote);
        // The agents are annotated POJOs bound through the facade: their cues are
        // @SpaceNotify subscriptions the binder deduplicates and runs off the
        // fabric's delivery thread; they act through the peer's spaces and vote.
        AgentSpaces spaces = new AgentSpaces(identity, clock);
        AgentSpaces.GroupContext group = spaces.register("audit-fleet", runtime.id(), runtime, discovery);
        group.capabilities(capabilities);   // so refreshCards() renews the vote advertisement too
        group.space(AUDIT, audit);
        group.space(VOTES, votes);
        group.vote(VOTES, vote);   // what @Ballot and @OnDecision on "votes" cast and watch with
        // Cards and advertisements are leased for 15 minutes and lapse unless
        // something re-publishes them. The refresh is due work on the node's loop
        // at its own deadline (srad/agentspaces-event-loop.md EL-L-05): the loop
        // sleeps between refreshes rather than waking every 250 ms to check, and
        // the registration ends with the group runtime.
        runtime.onDue("audit-card-refresh", new CardRefresh(spaces, clock, refreshEvery));
        node.startTicking(Duration.ofMillis(250));
        return new Peer(name, discipline, node, runtime, audit, votes, vote,
                discovery, capabilities, spaces, group);
    }

    /**
     * Re-publishes the bound agents' cards and the capability advertisements once per period: due work that names its
     * next deadline, and hands the signing and publishing to a one-shot on the node's time source so the loop never
     * waits on it.
     */
    private static final class CardRefresh implements ai.badmonkey.agentspaces.api.spi.DueWork {
        private final AgentSpaces spaces;
        private final ai.badmonkey.agentspaces.common.time.TimeSource time;
        private final long everyNanos;
        private long next = Long.MIN_VALUE;

        CardRefresh(AgentSpaces spaces, ai.badmonkey.agentspaces.common.time.TimeSource time, Duration every) {
            this.spaces = spaces;
            this.time = time;
            this.everyNanos = every.toNanos();
        }

        @Override
        public long run(long now) {
            if (next == Long.MIN_VALUE) {   // the first run: the first refresh is one period away
                next = now + everyNanos;
            } else if (now >= next) {       // the loop is the only caller
                time.schedule(Duration.ZERO, spaces::refreshCards);
                next = now + everyNanos;
            }
            return next;
        }
    }

    /**
     * Builds a target whose evidence bytes exceed the inline limit (so it is
     * content-addressed) from a list of planted issue specs, each
     * {@code findingId|discipline|confidence|severity|summary}.
     *
     * @param targetId the artifact id
     * @param name     a human label
     * @param specs    the planted issue specs
     * @return the target
     */
    public static AuditTarget target(String targetId, String name, String... specs) {
        Map<String, String> issues = new LinkedHashMap<>();
        for (String spec : specs) {
            String[] parts = spec.split("\\|", 5);
            issues.put(parts[0], parts[1] + "|" + parts[2] + "|" + parts[3] + "|" + parts[4]);
        }
        byte[] evidence = new byte[EVIDENCE_BYTES];
        byte[] seed = (targetId + name).getBytes(StandardCharsets.UTF_8);
        for (int i = 0; i < evidence.length; i++) {
            evidence[i] = seed[i % seed.length];
        }
        return new AuditTarget(targetId, name, issues, evidence);
    }

    /**
     * How far a panelist of one discipline trusts a finding raised in another:
     * fully in its own field, and at a discipline-specific weight elsewhere. The
     * weights are deliberately asymmetric — this is where cross-disciplinary
     * judgment lives.
     *
     * @param panel   the reviewing panelist's discipline
     * @param finding the finding's discipline
     * @return the trust weight in [0, 1]
     */
    public static double trust(String panel, String finding) {
        if (panel.equals(finding)) {
            return 1.0;
        }
        return CROSS_TRUST.getOrDefault(panel + ">" + finding, 0.8);
    }

    private static final Map<String, Double> CROSS_TRUST = Map.of(
            "SECURITY>LICENSING", 0.7,
            "LICENSING>PRIVACY", 0.5,
            "PRIVACY>LICENSING", 0.6);

    /**
     * A discipline's scanner: its cue is an {@link AuditTarget} (delivered once the
     * content-addressed evidence is local); for each planted issue in its own
     * discipline it raises a {@link Finding} and opens the panel's vote on it.
     */
    @AgentSpec(name = "scanner", description = "Raises findings in its discipline and opens their votes",
            goals = {"scan"})
    public static final class Scanner {
        private final Peer peer;

        public Scanner(Peer peer) {
            this.peer = peer;
        }

        @SpaceNotify(space = AUDIT, lease = "2h")
        public void scan(AuditTarget target) {
            for (Map.Entry<String, String> issue : target.issues().entrySet()) {
                String findingId = issue.getKey();
                String[] p = issue.getValue().split("\\|", 4);
                String discipline = p[0];
                if (!discipline.equals(peer.discipline())) {
                    continue;
                }
                int confidence = Integer.parseInt(p[1]);
                // raisedBy is informational; the finding's issuer is authenticated
                // and attested, which is what readAllIssued gives an auditor.
                peer.audit().write(new Finding(findingId, target.targetId(), discipline,
                        confidence, p[2], p[3], peer.audit().writer().orElseThrow().encoded()),
                        Lease.of(Duration.ofHours(2)));
                peer.vote().propose(findingId, "Confirm " + discipline + " finding: " + p[3],
                        VERDICTS, PANEL, Lease.of(Duration.ofHours(2)));
            }
        }
    }

    /**
     * Binds a discipline's scanner on its peer.
     *
     * @param peer the specialist's peer
     * @return the binding; close it to stop the scanner
     */
    public static AutoCloseable runScanner(Peer peer) {
        return peer.group().bind(new Scanner(peer));
    }

    /**
     * A panelist: its cue is the vote's own {@link VoteCapability.Proposal}, so the
     * ballot can never be refused as unknown; it weighs the finding's confidence by
     * how far it trusts the raising discipline and returns its option. The binder
     * casts the ballot as this agent, once per proposal.
     */
    @AgentSpec(name = "panelist", description = "Casts one signed ballot per finding",
            goals = {"adjudicate"})
    public static final class Panelist {
        private final Peer peer;

        public Panelist(Peer peer) {
            this.peer = peer;
        }

        @Ballot(space = VOTES, lease = "2h")
        public String judge(VoteCapability.Proposal proposal) {
            Finding finding = peer.audit().read(Template.of(Finding.class)
                    .where("findingId", eq(proposal.proposalId())), Duration.ofSeconds(10)).orElse(null);
            if (finding == null) {
                return null; // no finding on the record for this proposal: abstain
            }
            double weighted = finding.confidence() * trust(peer.discipline(), finding.discipline());
            return weighted >= CONFIRM_THRESHOLD ? "CONFIRMED" : "DISMISSED";
        }
    }

    /**
     * Binds a panelist on its peer.
     *
     * @param peer the specialist's peer
     * @return the binding; close it to stop the panelist
     */
    public static AutoCloseable runPanelist(Peer peer) {
        return peer.group().bind(new Panelist(peer));
    }

    /**
     * The lead: its cue is a closed vote. It writes the {@link AdjudicatedFinding}
     * for each decision, and once every finding on the target is adjudicated it
     * writes the {@link AuditReport}. A decision fires once per replica, so the
     * lead keeps each one in {@code pending} until it has recorded it: a read that
     * times out leaves the finding pending, and the next call retries it.
     */
    @AgentSpec(name = "lead", description = "Records each closed vote and assembles the report",
            goals = {"report"})
    public static final class Lead {
        /** How many times one decision tries to settle before it leaves the finding pending. */
        private static final int ATTEMPTS = 3;

        private final Peer peer;
        private final Duration readWait;
        private final Map<String, VoteCapability.Decision> pending = new ConcurrentHashMap<>();
        private final Set<String> adjudicated = ConcurrentHashMap.newKeySet();
        private final AtomicBoolean reported = new AtomicBoolean();

        public Lead(Peer peer) {
            this(peer, Duration.ofSeconds(10));
        }

        Lead(Peer peer, Duration readWait) {
            this.peer = peer;
            this.readWait = readWait;
        }

        @OnDecision(space = VOTES, lease = "2h")
        public void adjudicate(VoteCapability.Decision decision) {
            String findingId = decision.proposalId();
            pending.putIfAbsent(findingId, decision);
            for (int attempt = 0; attempt < ATTEMPTS && pending.containsKey(findingId); attempt++) {
                settle();
            }
        }

        /** The findings whose decisions have closed but are not yet on the record. */
        public Set<String> pending() {
            return Set.copyOf(pending.keySet());
        }

        /**
         * Records every pending decision whose target and finding it can read, and
         * writes the report once every finding on the target is adjudicated. A
         * decision it cannot record stays pending; call it again to retry.
         */
        public synchronized void settle() {
            if (reported.get() || pending.isEmpty()) {
                return;
            }
            // The target's evidence is content-addressed; the timed read waits for
            // the block rather than reporting an unknown hash.
            AuditTarget target = peer.audit().read(Template.of(AuditTarget.class), readWait)
                    .orElse(null);
            String targetCid = target == null ? null : targetCid();
            if (targetCid == null) {
                return;
            }
            for (VoteCapability.Decision decision : List.copyOf(pending.values())) {
                String findingId = decision.proposalId();
                Finding finding = peer.audit().read(Template.of(Finding.class)
                        .where("findingId", eq(findingId)), readWait).orElse(null);
                if (finding == null) {
                    continue;
                }
                Map<String, Integer> tally = decision.tally();
                peer.audit().write(new AdjudicatedFinding(findingId, finding.discipline(),
                        finding.severity(), decision.winner(),
                        tally.getOrDefault("CONFIRMED", 0), tally.getOrDefault("DISMISSED", 0),
                        targetCid), Lease.of(Duration.ofHours(2)));
                adjudicated.add(findingId);
                pending.remove(findingId);
            }
            if (adjudicated.size() >= target.issues().size() && reported.compareAndSet(false, true)) {
                List<AdjudicatedFinding> all = peer.audit()
                        .readAll(Template.of(AdjudicatedFinding.class), 200);
                List<AdjudicatedFinding> confirmed = all.stream()
                        .filter(a -> a.verdict().equals("CONFIRMED")).toList();
                List<String> confirmedIds = confirmed.stream()
                        .map(AdjudicatedFinding::findingId).sorted().toList();
                peer.audit().write(new AuditReport(target.targetId(), targetCid,
                        confirmed.size(), all.size() - confirmed.size(),
                        riskVerdict(confirmed), confirmedIds, millis(),
                        peer.audit().writer().orElseThrow().encoded()),
                        Lease.of(Duration.ofHours(2)));
            }
        }

        /** The CID the target's audit entry carries for its block (its payload reference), or null while none is held. */
        private String targetCid() {
            return peer.audit().readAllEntries(Template.of(AuditTarget.class), 1).stream()
                    .findFirst()
                    .flatMap(entry -> peer.audit().recordOf(entry.entryId()))
                    .map(EntryRecord::payloadRef)
                    .orElse(null);
        }
    }

    /**
     * Binds the lead on its peer.
     *
     * @param peer the lead's peer
     * @return the binding; close it to stop the lead
     */
    public static AutoCloseable runLead(Peer peer) {
        return peer.group().bind(new Lead(peer));
    }

    /**
     * The release risk verdict from the confirmed findings: a confirmed critical
     * (or two confirmed highs) is a HIGH-risk release; any confirmed high or
     * medium is MEDIUM; a confirmed low alone is LOW; nothing confirmed passes.
     *
     * @param confirmed the confirmed findings
     * @return the risk verdict
     */
    public static String riskVerdict(List<AdjudicatedFinding> confirmed) {
        boolean critical = confirmed.stream().anyMatch(f -> f.severity().equals("CRITICAL"));
        long highs = confirmed.stream().filter(f -> f.severity().equals("HIGH")).count();
        boolean mediumOrHigh = confirmed.stream()
                .anyMatch(f -> f.severity().equals("HIGH") || f.severity().equals("MEDIUM"));
        if (critical || highs >= 2) {
            return "HIGH";
        }
        if (mediumOrHigh) {
            return "MEDIUM";
        }
        return confirmed.isEmpty() ? "PASS" : "LOW";
    }

    private static long millis() {
        return System.currentTimeMillis();
    }

    private static void sleep(long ms) {
        try {
            Thread.sleep(ms);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }

    /**
     * Runs the fleet: a panel of three discipline specialists and a lead auditor
     * adjudicate a release with four planted problems.
     *
     * @param args unused
     * @throws Exception on startup failure
     */
    public static void main(String[] args) throws Exception {
        System.out.println("audit-fleet: a panel adjudicates a release, no central reviewer\n");
        Panel panel = Panel.generate();
        Peer security = startPeer(panel, "audit-security", "SECURITY", 7681, 0);
        Peer licensing = startPeer(panel, "audit-licensing", "LICENSING", 7682, 7681);
        Peer privacy = startPeer(panel, "audit-privacy", "PRIVACY", 7683, 7681);
        Peer lead = startPeer(panel, "audit-lead", "LEAD", 7684, 7681);
        List<Peer> fleet = List.of(security, licensing, privacy, lead);
        List<AutoCloseable> agents = new ArrayList<>();
        try {
            agents.add(runScanner(security));
            agents.add(runScanner(licensing));
            agents.add(runScanner(privacy));
            agents.add(runPanelist(security));
            agents.add(runPanelist(licensing));
            agents.add(runPanelist(privacy));
            agents.add(runLead(lead));
            sleep(1500);

            // A release candidate with four planted problems across three fields.
            AuditTarget target = target("release-7.4.0", "billing-service 7.4.0",
                    "SEC-1|SECURITY|95|CRITICAL|hardcoded database credential in application.yml",
                    "LIC-1|LICENSING|85|HIGH|GPL-3.0 dependency bundled in a proprietary artifact",
                    "PRIV-1|PRIVACY|70|MEDIUM|customer email logged at DEBUG in the payment path",
                    "SEC-2|SECURITY|55|LOW|stack traces returned verbatim in 500 responses");
            security.audit().write(target, Lease.of(Duration.ofHours(2)));
            System.out.println("under audit: " + target.name() + " (4 planted findings)\n");

            AuditReport report = awaitReport(lead, Duration.ofSeconds(60));
            if (report == null) {
                System.out.println("no report assembled within the window");
                return;
            }

            System.out.println("== adjudicated findings (signed quorum votes) ==");
            lead.audit().readAll(Template.of(AdjudicatedFinding.class), 200).stream()
                    .sorted(Comparator.comparing(AdjudicatedFinding::findingId))
                    .forEach(a -> System.out.printf(
                            "  %-6s %-9s %-8s -> %-9s (confirm %d / dismiss %d)%n",
                            a.findingId(), a.discipline(), a.severity(), a.verdict(),
                            a.confirmVotes(), a.dismissVotes()));

            System.out.println("\n== audit report ==");
            System.out.println("  artifact       : " + report.targetId());
            System.out.println("  target (CID)   : " + report.targetCid());
            System.out.println("  confirmed      : " + report.confirmed()
                    + "  " + report.confirmedFindings());
            System.out.println("  dismissed      : " + report.dismissed());
            System.out.println("  risk verdict   : " + report.riskVerdict()
                    + "  (assembled by " + report.assembledBy() + ")");
            System.out.println("\nEvery verdict is a majority of signed ballots against the");
            System.out.println("artifact's content hash. LIC-1 carried on cross-discipline");
            System.out.println("backing; PRIV-1 survived a licensing dissent; SEC-2 was");
            System.out.println("dismissed when only its author stood behind it. No reviewer");
            System.out.println("was in charge; the trust-weighted panel decided.");
        } finally {
            agents.forEach(agent -> {
                try {
                    agent.close();
                } catch (Exception ignored) {
                    // best effort
                }
            });
            fleet.forEach(Peer::close);
            // exec:java drops the demo's class loader as soon as main returns, and a
            // frame still being forwarded on a delivery thread would load its next
            // class from the closed loader. Give those deliveries a moment to finish.
            sleep(500);
        }
    }

    private static AuditReport awaitReport(Peer peer, Duration timeout)
            throws InterruptedException {
        long deadline = System.nanoTime() + timeout.toNanos();
        while (System.nanoTime() < deadline) {
            Optional<AuditReport> report = peer.audit().read(Template.of(AuditReport.class));
            if (report.isPresent()) {
                return report.get();
            }
            Thread.sleep(250);
        }
        return null;
    }
}
