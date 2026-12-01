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
package ai.badmonkey.agentspaces.flagship.petclinic;

import ai.badmonkey.agentspaces.agent.AgentSpaces;
import ai.badmonkey.agentspaces.agent.Entries;
import ai.badmonkey.agentspaces.agent.annotation.AgentSpec;
import ai.badmonkey.agentspaces.agent.annotation.SpaceNotify;
import ai.badmonkey.agentspaces.agent.annotation.SpaceReduce;
import ai.badmonkey.agentspaces.api.ad.GroupAdvertisement;
import ai.badmonkey.agentspaces.api.ad.PeerAdvertisement;
import ai.badmonkey.agentspaces.api.space.ConflictStrategyType;
import ai.badmonkey.agentspaces.api.space.Lease;
import ai.badmonkey.agentspaces.api.space.Template;
import ai.badmonkey.agentspaces.api.spi.Transport;
import ai.badmonkey.agentspaces.capabilities.orderedlog.OrderedTakes;
import ai.badmonkey.agentspaces.capabilities.runtime.CapabilityPipes;
import ai.badmonkey.agentspaces.capabilities.runtime.CapabilityRuntime;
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
import java.util.List;

/**
 * The gentlest on-ramp to AgentSpaces: a small veterinary clinic run entirely by
 * <em>service choreography</em>. There is no orchestrator and no work queue. Each
 * agent watches the one kind of entry that is its cue (a
 * {@linkplain ReplicatedSpace#notify subscription}, or a fold for the schedulers),
 * and reacts by writing the next kind of entry, which is in turn some other
 * agent's cue. Work flows through the clinic because each stage knows only what
 * to watch for and what to produce, exactly the way a real front desk, triage
 * nurse, schedulers, and vets hand a patient along without anyone conducting.
 *
 * <p>The pipeline is four steps over one shared space:
 *
 * <pre>
 *   owner writes  VisitRequest ─▶ nurse writes Triage ─▶ a scheduler writes
 *   Appointment ─▶ the named vet writes VisitRecord
 * </pre>
 *
 * <p>Every arrow is an annotated method on an ordinary object. The nurse and the
 * vets use {@code @SpaceNotify}, the space's {@code notify} subscription with the
 * discipline it asks of you (deliver each entry once, react off the fabric's
 * delivery thread, write the result back) applied by the binder; the two
 * schedulers use {@code @SpaceReduce} in {@code ORDERED} mode, which folds each
 * {@link Triage} into the one slot book in the space, every triage once, one
 * scheduler at a time, decided by an ordered log. Because the space is
 * replicated, each agent runs its own copy and reacts to entries as they arrive
 * over the fabric, so the same code would run unchanged with every agent on a
 * different machine.
 *
 * <p><b>Read this one first.</b> The other example apps layer on auctions, quorum
 * votes, and content addressing; this one is just the space, {@code notify}, and
 * one reduce, so it is the clearest picture of what "coordinate through the
 * space" means.
 */
public final class PetClinicFleet {

    /** An owner's request to be seen. The head of the pipeline. */
    public record VisitRequest(String requestId, String petName, String owner,
                               String species, String reason) {
    }

    /** The triage nurse's assessment: how urgent this visit is. */
    public record Triage(String requestId, String petName, String acuity, String note) {
    }

    /**
     * A scheduler's booking: which vet sees the pet, and when. {@code bookedBy}
     * names the scheduler that folded the triage, so a reader of the space can
     * see both schedulers at work on the one book.
     */
    public record Appointment(String requestId, String petName, String vet,
                              String slot, String acuity, String bookedBy) {
    }

    /**
     * The clinic's slot book: whose turn the next routine visit is and the next
     * open slot. It is the schedulers' one accumulator, an entry in the clinic
     * space advanced once per triage, so both schedulers book from the same book
     * and a restarted scheduler continues where the book says.
     */
    public record SlotBook(int routineTurn, int nextSlot) {
    }

    /** The finished visit chart the vet writes up. */
    public record VisitRecord(String requestId, String petName, String vet,
                              String diagnosis, String treatment) {
    }

    /**
     * One assembled member of the clinic: a fabric node and its clinic-space
     * replica. A voter in the booking log also holds the log's coordinator and
     * what drives the log on the peer's tick; both are null on any other peer.
     */
    public record Peer(String name, PeerIdentity identity, PeerNode node, GroupRuntime runtime,
                       ReplicatedSpace clinic, AgentSpaces.GroupContext group,
                       OrderedTakes bookingLog, AutoCloseable logDriver) {

        /** Whether this peer votes in the booking log, which a scheduler's peer must. */
        public boolean keepsTheBook() {
            return bookingLog != null;
        }

        /** Shuts the peer down. */
        public void close() {
            group.binder().close();
            if (logDriver != null) {
                try {
                    logDriver.close();
                } catch (Exception e) {
                    throw new IllegalStateException("failed stopping the booking log on " + name, e);
                }
            }
            clinic.close();
            node.close();
        }
    }

    /** The one space the whole clinic coordinates through. */
    public static final String CLINIC = "clinic";
    /** The reduce's name: the tickets and the slot book's tags carry it. */
    public static final String SLOT_BOOK = "slot-book";

    private static final String HOST = "127.0.0.1";
    /** The clinic's two vets; the first is on call for anything urgent. */
    public static final List<String> VETS = List.of("dr-song", "dr-ruiz");
    /** The vet who takes every urgent or emergency case. */
    public static final String ON_CALL = "dr-song";

    private PetClinicFleet() {
    }

    /** The clinic group. */
    public static GroupAdvertisement group() {
        GroupId groupId = GroupId.fromFounding(
                "petclinic-fleet-v1".getBytes(StandardCharsets.UTF_8));
        return new GroupAdvertisement("aspace://" + groupId.value(),
                PeerIdentity.generate().peerId(), groupId, Instant.EPOCH,
                Duration.ofDays(365), "petclinic-fleet",
                GroupAdvertisement.MembershipPolicy.OPEN, ConflictStrategyType.LEASE_RACE,
                GroupAdvertisement.GossipParameters.defaults());
    }

    /**
     * Assembles one clinic member that does not keep the book: the nurse's, a
     * vet's. Every member shares the same {@code clinic} space; that shared space
     * is the only thing they have in common, and it is enough.
     *
     * @param name     the agent name
     * @param port     the TCP port
     * @param seedPort an existing member's port, or 0 for the first
     * @return the running peer
     * @throws Exception if the port cannot be bound
     */
    public static Peer startPeer(String name, int port, int seedPort) throws Exception {
        return startPeer(PeerIdentity.generate(), name, port, seedPort, List.of());
    }

    /**
     * Assembles one clinic member, a voter in the booking log when its identity
     * is among {@code bookKeepers}. The booking log is a small Raft log over the
     * clinic space: every take a scheduler makes, the slot book's ticket, each
     * triage, each retired book, is a claim the log commits in one order that
     * every voter applies identically, so two schedulers on two peers never fold
     * the book at once and never fold one triage twice. Every voter must be
     * given the same list; a scheduler's peer must be one of them. Three voters
     * keep the log up while any two are up.
     *
     * @param identity    the peer's identity, generated beforehand so the voters can be listed
     * @param name        the agent name
     * @param port        the TCP port
     * @param seedPort    an existing member's port, or 0 for the first
     * @param bookKeepers the booking log's voters, the same list on every voter; empty for none
     * @return the running peer
     * @throws Exception if the port cannot be bound
     */
    public static Peer startPeer(PeerIdentity identity, String name, int port, int seedPort,
                                 List<PeerId> bookKeepers) throws Exception {
        return startPeer(identity, name, new TcpTransport(), HOST + ":" + port,
                seedPort == 0 ? null : HOST + ":" + seedPort, bookKeepers);
    }

    /**
     * Assembles one clinic member on any transport. The clinic runs over TCP; a test can seat the
     * same members on an in-process fabric, where a scripted member's frames can be held or delayed
     * at a named protocol step, which a real network does only at a rate.
     *
     * @param identity    the peer's identity
     * @param name        the agent name
     * @param transport   the transport to listen and dial on
     * @param address     this peer's address on that transport
     * @param seedAddress an existing member's address, or null for the first
     * @param bookKeepers the booking log's voters, the same list on every voter; empty for none
     * @return the running peer
     * @throws Exception if the address cannot be bound
     */
    public static Peer startPeer(PeerIdentity identity, String name, Transport transport, String address,
                                 String seedAddress, List<PeerId> bookKeepers) throws Exception {
        PeerNode node = PeerNode.builder(identity).build();
        node.listen(transport, address);
        List<PeerAdvertisement.Endpoint> seeds = seedAddress == null ? List.of()
                : List.of(new PeerAdvertisement.Endpoint(transport.scheme(), seedAddress, 0));
        GroupRuntime runtime = node.joinGroup(group(),
                new GroupMembership.Config(Duration.ofSeconds(30), Duration.ofSeconds(2), 2),
                seeds);
        // The library's default settle window (200 ms) stays: it only times a LEASE_RACE take, and no
        // agent here makes one. The schedulers take through the booking log, which decides by the log's
        // order, not by how fast a rival claim travels; the nurse and the vets do not take at all.
        ReplicatedSpace clinic = ReplicatedSpace.builder(runtime, CLINIC, identity, name).build();
        // The agents are annotated POJOs bound through the facade (the starter
        // does this for Spring beans); no identity or threading code in them. The
        // discovery service is null on purpose: this teaching fleet routes by entry
        // type and publishes no agent cards.
        AgentSpaces spaces = new AgentSpaces(identity, InstantSource.system());
        AgentSpaces.GroupContext group = spaces.register("petclinic-fleet", runtime.id(), runtime, null);
        group.space(CLINIC, clinic);
        OrderedTakes bookingLog = null;
        AutoCloseable logDriver = null;
        int voter = bookKeepers.indexOf(identity.peerId());
        if (voter >= 0) {
            CborCodec codec = CborCodec.defaultCodec();
            // The coordinator takes as this peer's clinic writer (the same identity and name), which is
            // what lets the scheduler's binding complete the claims the log decides for it.
            bookingLog = OrderedTakes.over(new CapabilityPipes(runtime, codec), codec, identity, name,
                    bookKeepers, InstantSource.system(), voter + 1L, clinic);
            // The capability runtime puts the log on the peer's tick, which drives its elections and
            // heartbeats. Its discovery service carries only the log's own advertisement, not agent
            // cards: those come from the group's discovery service, which stays null.
            DiscoveryService discovery = new DiscoveryService(runtime,
                    new AdCache(codec, InstantSource.system()), codec, identity.peerId());
            CapabilityRuntime capabilities = new CapabilityRuntime(runtime, discovery, identity);
            capabilities.register(bookingLog.raft());
            group.capabilities(capabilities).ordered(CLINIC, bookingLog);
            logDriver = () -> {
                capabilities.close();
                discovery.close();
            };
        }
        node.startTicking(Duration.ofMillis(250));
        return new Peer(name, identity, node, runtime, clinic, group, bookingLog, logDriver);
    }

    // ----------------------------------------------------------------- the agents

    /**
     * The triage nurse. Its cue is a {@link VisitRequest}; its output is a
     * {@link Triage}. It reads the reason for the visit, assigns an acuity, and
     * writes the assessment back to the space, where the schedulers are waiting
     * for it. The nurse never talks to a scheduler directly; it only writes. The
     * returned entry is that write: a {@code @SpaceNotify} method that returns a
     * value hands the next entry of the flow to the binder.
     */
    @AgentSpec(name = "triage-nurse", description = "Assigns acuity to each visit request",
            goals = {"triage"})
    public static final class Nurse {
        @SpaceNotify(space = CLINIC, lease = "4h", resultLease = "4h")
        public Triage assess(VisitRequest request) {
            return new Triage(request.requestId(), request.petName(),
                    triageAcuity(request.reason()), "triaged from: " + request.reason());
        }
    }

    /**
     * A scheduler: books each triaged visit. Emergencies and urgent cases go to
     * the on-call vet at once; routine cases are shared round-robin between the
     * vets at the next open slots. The slot book is the only mutable clinic
     * state, and it lives in the clinic space as one {@link SlotBook} entry: the
     * method folds a triage into the book and the binder completes the triage
     * with the new book atomically. The appointment is the fork's side output,
     * written after the book.
     *
     * <p>The clinic runs two schedulers at once, on two peers, and keeps one
     * book. That is what {@code mode = ORDERED} buys. With no key every triage
     * folds into one accumulator, and the binder serializes the folds of a key
     * with a ticket; in {@code ORDERED} mode the ticket, each triage, and each
     * retired book are taken through the booking log, so the log's commit order,
     * the same on every voter, decides which scheduler holds the book. The
     * other scheduler waits for the next ticket. Neither can fold a triage the
     * other folded, and neither can fold while the other holds the book.
     *
     * <p>The default, {@code LEASED}, takes the ticket through the space's claim
     * race. That is exact within one process and best effort across replicas: a
     * rival claim that arrives after the settle window leaves two schedulers both
     * sure they hold the book, and both book the same slot. The gossip's repair
     * of a pruned edge delivers a claim that late as a matter of course, so
     * {@code LEASED} suits one scheduler, and two need {@code ORDERED}.
     *
     * <p>A burst of folds longer than the 30 s take lease keeps the ticket: the
     * holder renews before each fold, and every voter merges the holder's renewal
     * of the claim its log decided (fixed in the core 2026-11-15; before that a
     * voter refused it and the other scheduler could take the ticket mid-burst).
     * {@code BookingLogRenewalTest} asserts it.
     */
    @AgentSpec(name = "scheduler", description = "Books each triaged visit with a vet",
            goals = {"schedule"})
    public static final class Scheduler {
        private final String schedulerName;

        public Scheduler(String schedulerName) {
            this.schedulerName = schedulerName;
        }

        @SpaceReduce(space = CLINIC, name = SLOT_BOOK, mode = SpaceReduce.Mode.ORDERED,
                lease = "30s", accumulatorLease = "7d", produces = Appointment.class)
        public Entries book(SlotBook book, Triage triage) {
            SlotBook current = book == null ? new SlotBook(0, 0) : book;
            boolean urgent = triage.acuity().equals("EMERGENCY")
                    || triage.acuity().equals("URGENT");
            String vet = urgent ? ON_CALL : VETS.get(current.routineTurn() % VETS.size());
            String slot = urgent ? "immediate" : slotLabel(current.nextSlot());
            SlotBook next = urgent ? current
                    : new SlotBook(current.routineTurn() + 1, current.nextSlot() + 1);
            return Entries.of(next, new Appointment(triage.requestId(), triage.petName(), vet, slot,
                    triage.acuity(), schedulerName));
        }
    }

    /**
     * A vet. Its cue is an {@link Appointment} addressed to it; its output is the
     * finished {@link VisitRecord}. Both vets see every appointment, and each
     * simply ignores the ones not addressed to it: the space fans the entry out to
     * both, and the addressing decides who acts. That is all "routing" is here, a
     * field on an entry and a guard in a method. Returning {@code null} writes
     * nothing.
     */
    @AgentSpec(name = "vet", description = "Sees the pets booked with it and writes the chart",
            goals = {"treat"})
    public static final class Vet {
        private final String vetName;

        public Vet(String vetName) {
            this.vetName = vetName;
        }

        @SpaceNotify(space = CLINIC, lease = "4h", resultLease = "4h")
        public VisitRecord see(Appointment appointment) {
            if (!appointment.vet().equals(vetName)) {
                return null; // not mine
            }
            String[] outcome = diagnose(appointment.petName());
            return new VisitRecord(appointment.requestId(), appointment.petName(), vetName,
                    outcome[0], outcome[1]);
        }
    }

    /** Binds the nurse on a peer; close the binding to stop it. */
    public static AutoCloseable runNurse(Peer peer) {
        return peer.group().bind(new Nurse());
    }

    /**
     * Binds a scheduler on a peer that keeps the book; close the binding to stop it.
     *
     * @param peer a voter in the booking log
     * @return the binding
     */
    public static AutoCloseable runScheduler(Peer peer) {
        if (!peer.keepsTheBook()) {
            throw new IllegalArgumentException(peer.name() + " is not in the booking log; start it"
                    + " with startPeer(identity, name, port, seedPort, bookKeepers) and its identity"
                    + " among the bookKeepers");
        }
        return peer.group().bind(new Scheduler(peer.name()));
    }

    /**
     * Binds a vet on a peer; close the binding to stop it.
     *
     * @param peer    the vet's peer
     * @param vetName the vet this agent is
     * @return the binding
     */
    public static AutoCloseable runVet(Peer peer, String vetName) {
        return peer.group().bind(new Vet(vetName));
    }

    // ------------------------------------------------------------ clinic judgment

    /**
     * The triage rule: a tiny keyword classifier standing in for a real triage
     * protocol. Emergencies are life-threatening; urgent cases need same-day care;
     * everything else is routine.
     *
     * @param reason the owner's stated reason
     * @return the acuity, one of {@code EMERGENCY}, {@code URGENT}, {@code ROUTINE}
     */
    public static String triageAcuity(String reason) {
        String r = reason.toLowerCase();
        if (containsAny(r, "hit by car", "bleeding", "seizure", "collapse", "not breathing",
                "poison")) {
            return "EMERGENCY";
        }
        if (containsAny(r, "not eating", "lethargic", "vomiting", "limping", "in pain",
                "swelling")) {
            return "URGENT";
        }
        return "ROUTINE";
    }

    /** A canned diagnosis and treatment per pet, standing in for the real exam. */
    private static String[] diagnose(String petName) {
        return switch (petName) {
            case "Rocky" -> new String[]{"stable after collision; no fractures on X-ray",
                    "overnight observation, pain management, recheck in 24h"};
            case "Milo" -> new String[]{"early gastrointestinal infection",
                    "subcutaneous fluids and antibiotics, recheck in 48h"};
            case "Bella" -> new String[]{"healthy on annual exam, slightly overweight",
                    "diet plan and dental cleaning, recheck in six months"};
            case "Luna" -> new String[]{"healthy; due vaccinations administered",
                    "booster given, no follow-up needed"};
            default -> new String[]{"examined, no acute findings", "monitor and recheck as needed"};
        };
    }

    private static boolean containsAny(String haystack, String... needles) {
        for (String needle : needles) {
            if (haystack.contains(needle)) {
                return true;
            }
        }
        return false;
    }

    /**
     * The label of a routine slot: half-hours from 09:00.
     *
     * @param index the slot's place in the book, from 0
     * @return the slot, such as {@code 09:30}
     */
    public static String slotLabel(int index) {
        int minutes = 9 * 60 + index * 30;
        return String.format("%02d:%02d", minutes / 60, minutes % 60);
    }

    private static void sleep(long ms) {
        try {
            Thread.sleep(ms);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }

    /**
     * Runs the clinic: a front desk, a nurse, two schedulers, and two vets, seeing
     * four pets through from request to finished chart with nobody in charge.
     *
     * @param args unused
     * @throws Exception on startup failure
     */
    public static void main(String[] args) throws Exception {
        System.out.println("petclinic-fleet: a clinic that runs itself by choreography\n");
        // The booking log's three voters: the two schedulers' peers and the front desk, which
        // schedules nothing but keeps the log up while either scheduler's peer is down.
        PeerIdentity deskId = PeerIdentity.generate();
        PeerIdentity firstId = PeerIdentity.generate();
        PeerIdentity secondId = PeerIdentity.generate();
        List<PeerId> bookKeepers = List.of(deskId.peerId(), firstId.peerId(), secondId.peerId());
        Peer frontDesk = startPeer(deskId, "front-desk", 7781, 0, bookKeepers);
        Peer nurse = startPeer("triage-nurse", 7782, 7781);
        Peer scheduler = startPeer(firstId, "scheduler", 7783, 7781, bookKeepers);
        Peer scheduler2 = startPeer(secondId, "scheduler-2", 7784, 7781, bookKeepers);
        Peer song = startPeer(ON_CALL, 7785, 7781);
        Peer ruiz = startPeer("dr-ruiz", 7786, 7781);
        List<Peer> clinic = List.of(frontDesk, nurse, scheduler, scheduler2, song, ruiz);
        List<AutoCloseable> subs = List.of(
                runNurse(nurse), runScheduler(scheduler), runScheduler(scheduler2),
                runVet(song, "dr-song"), runVet(ruiz, "dr-ruiz"));
        try {
            // Let the members find each other and the booking log elect its leader.
            for (int tick = 0; tick < 60 && frontDesk.bookingLog().raft().leader().isEmpty(); tick++) {
                sleep(250);
            }
            sleep(1500);

            // The front desk takes four requests as the owners walk in. It writes them and
            // walks away; the rest of the clinic reacts on its own.
            List<VisitRequest> requests = List.of(
                    new VisitRequest("v-1", "Bella", "Ada", "dog", "overdue for annual checkup"),
                    new VisitRequest("v-2", "Milo", "Ben", "cat", "not eating, lethargic 2 days"),
                    new VisitRequest("v-3", "Rocky", "Cleo", "dog", "hit by car"),
                    new VisitRequest("v-4", "Luna", "Dov", "rabbit", "routine vaccination booster"));
            for (VisitRequest request : requests) {
                frontDesk.clinic().write(request, Lease.of(Duration.ofHours(4)));
                sleep(1500);
            }
            System.out.println("front desk logged 4 visit requests; the clinic takes it "
                    + "from here\n");

            // Watch the finished charts appear as the pipeline runs.
            List<VisitRecord> records = List.of();
            for (int tick = 0; tick < 120; tick++) {
                records = frontDesk.clinic().readAll(Template.of(VisitRecord.class), 100);
                if (records.size() >= requests.size()) {
                    break;
                }
                sleep(500);
            }

            System.out.println("== the day's charts ==");
            records.stream()
                    .sorted(java.util.Comparator.comparing(VisitRecord::requestId))
                    .forEach(rec -> {
                        Appointment appt = frontDesk.clinic().readAll(
                                Template.of(Appointment.class), 100).stream()
                                .filter(a -> a.requestId().equals(rec.requestId()))
                                .findFirst().orElse(null);
                        String acuity = appt == null ? "?" : appt.acuity();
                        String slot = appt == null ? "?" : appt.slot();
                        String by = appt == null ? "?" : appt.bookedBy();
                        System.out.printf("  %-6s %-9s %-9s @ %-9s [seen, booked by %s]%n"
                                        + "    dx: %s%n    rx: %s%n",
                                rec.petName(), rec.vet(), slot, acuity, by, rec.diagnosis(),
                                rec.treatment());
                    });
            System.out.println("\nEvery pet was requested, triaged, scheduled, and seen with no");
            System.out.println("coordinator: the nurse watched for requests, two schedulers for");
            System.out.println("triage, the vets for their own appointments. The space carried");
            System.out.println("the work from one to the next, and the booking log kept the two");
            System.out.println("schedulers on one slot book.");
        } finally {
            for (AutoCloseable sub : subs) {
                sub.close();
            }
            clinic.forEach(Peer::close);
        }
    }
}
