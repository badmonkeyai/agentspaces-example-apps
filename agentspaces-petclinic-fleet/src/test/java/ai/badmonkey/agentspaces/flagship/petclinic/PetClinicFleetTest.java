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

import ai.badmonkey.agentspaces.agent.reduce.Reductions;
import ai.badmonkey.agentspaces.api.space.Lease;
import ai.badmonkey.agentspaces.api.space.Template;
import ai.badmonkey.agentspaces.common.id.PeerId;
import ai.badmonkey.agentspaces.flagship.petclinic.PetClinicFleet.Appointment;
import ai.badmonkey.agentspaces.flagship.petclinic.PetClinicFleet.Peer;
import ai.badmonkey.agentspaces.flagship.petclinic.PetClinicFleet.SlotBook;
import ai.badmonkey.agentspaces.flagship.petclinic.PetClinicFleet.Triage;
import ai.badmonkey.agentspaces.flagship.petclinic.PetClinicFleet.VisitRecord;
import ai.badmonkey.agentspaces.flagship.petclinic.PetClinicFleet.VisitRequest;
import ai.badmonkey.agentspaces.identity.PeerIdentity;
import ai.badmonkey.agentspaces.measure.Direction;
import ai.badmonkey.agentspaces.measure.Kind;
import ai.badmonkey.agentspaces.measure.Measure;
import ai.badmonkey.agentspaces.measure.Measurement;
import ai.badmonkey.agentspaces.measure.Params;
import ai.badmonkey.agentspaces.measure.Rec;
import ai.badmonkey.agentspaces.measure.Unit;
import ai.badmonkey.agentspaces.measure.Wait;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;

import java.io.IOException;
import java.net.ServerSocket;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.function.BooleanSupplier;
import java.util.stream.Collectors;
import java.util.stream.IntStream;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * The clinic choreography over real TCP: a notify-driven nurse and vets, and two schedulers on two
 * peers, bound at the same time, folding every triage into one slot book through the booking log.
 */
class PetClinicFleetTest {

    /**
     * Every liveness wait is a ceiling, not an estimate: it returns as soon as its condition holds,
     * and the measured duration is recorded (agentspaces-test-measure) and printed as a PETCLINIC-MEASURE line. The longest typical wait is
     * the first four charts, about 1.3 s; a ticket left by a stopped scheduler can hold the book for
     * its 30 s take lease, so the ceiling is twice that.
     */
    private static final Duration CEILING = Duration.ofSeconds(60);
    /**
     * How far apart the walk-ins arrive. A scheduler holding the book keeps folding while triages
     * arrive within its poll (1 s), so a burst goes to one scheduler; a gap ends its hold, and the
     * next triage is a fresh race between the two through the log.
     */
    private static final Duration WALK_IN_GAP = Duration.ofMillis(2500);
    /**
     * At most this many walk-ins before both schedulers must have booked one. In exploration runs
     * the scheduler that lost the morning won 4 to 9 of the next 16 races, so one to three walk-ins
     * is typical and thirty in a row to one scheduler is a failure worth reading.
     */
    private static final int MAX_WALK_INS = 30;

    private static final List<java.util.logging.Logger> TRACED = new ArrayList<>();

    static {
        // -Dpetclinic.trace=true prints the reduce's ticket and fold decisions with timestamps, so a
        // failure reads as a timeline. The loggers are held, since the log manager keeps them weakly.
        if (Boolean.getBoolean("petclinic.trace")) {
            System.setProperty("java.util.logging.SimpleFormatter.format", "%1$tT.%1$tL %4$s %3$s %5$s%6$s%n");
            for (String name : List.of("ai.badmonkey.agentspaces.agent.reduce", "ai.badmonkey.agentspaces.agent.join")) {
                java.util.logging.Logger logger = java.util.logging.Logger.getLogger(name);
                logger.setLevel(java.util.logging.Level.FINE);
                java.util.logging.ConsoleHandler console = new java.util.logging.ConsoleHandler();
                console.setLevel(java.util.logging.Level.FINE);
                console.setFormatter(new java.util.logging.SimpleFormatter());
                logger.addHandler(console);
                TRACED.add(logger);
            }
        }
    }

    private static int freePort() throws IOException {
        try (ServerSocket socket = new ServerSocket(0, 50, java.net.InetAddress.getLoopbackAddress())) {
            return socket.getLocalPort();
        }
    }

    @Test
    @Timeout(600)
    void everyPetIsTriagedScheduledAndSeenWithNoOrchestrator() throws Exception {
        // The booking log's voters: the front desk and both schedulers' peers, the same list on each.
        PeerIdentity deskId = PeerIdentity.generate();
        PeerIdentity firstId = PeerIdentity.generate();
        PeerIdentity secondId = PeerIdentity.generate();
        List<PeerId> bookKeepers = List.of(deskId.peerId(), firstId.peerId(), secondId.peerId());
        int seed = freePort();
        Peer frontDesk = PetClinicFleet.startPeer(deskId, "front-desk", seed, 0, bookKeepers);
        Peer nurse = PetClinicFleet.startPeer("triage-nurse", freePort(), seed);
        Peer scheduler = PetClinicFleet.startPeer(firstId, "scheduler", freePort(), seed, bookKeepers);
        Peer scheduler2 = PetClinicFleet.startPeer(secondId, "scheduler-2", freePort(), seed, bookKeepers);
        Peer song = PetClinicFleet.startPeer("dr-song", freePort(), seed);
        Peer ruiz = PetClinicFleet.startPeer("dr-ruiz", freePort(), seed);
        List<Peer> clinic = List.of(frontDesk, nurse, scheduler, scheduler2, song, ruiz);
        List<Peer> voters = List.of(frontDesk, scheduler, scheduler2);
        // Two schedulers on two peers, bound at once and both live for the whole day.
        AutoCloseable firstScheduler = PetClinicFleet.runScheduler(scheduler);
        List<AutoCloseable> subs = new ArrayList<>(List.of(
                PetClinicFleet.runNurse(nurse),
                firstScheduler,
                PetClinicFleet.runScheduler(scheduler2),
                PetClinicFleet.runVet(song, "dr-song"),
                PetClinicFleet.runVet(ruiz, "dr-ruiz")));
        try {
            // The log needs a leader every voter knows before a scheduler can take anything.
            measure("petclinic.log.leader", () -> voters.stream().allMatch(p -> p.bookingLog().raft().leader().isPresent()));

            List<VisitRequest> requests = List.of(
                    new VisitRequest("v-1", "Bella", "Ada", "dog", "overdue for annual checkup"),
                    new VisitRequest("v-2", "Milo", "Ben", "cat", "not eating, lethargic 2 days"),
                    new VisitRequest("v-3", "Rocky", "Cleo", "dog", "hit by car"),
                    new VisitRequest("v-4", "Luna", "Dov", "rabbit", "routine vaccination booster"));
            for (VisitRequest request : requests) {
                frontDesk.clinic().write(request, Lease.of(Duration.ofHours(4)));
            }

            // Every request flows all the way to a finished chart, no orchestrator.
            measure("petclinic.charts.first-four", () -> records(frontDesk).size() >= 4);
            List<VisitRecord> records = records(frontDesk);
            assertThat(records).extracting(VisitRecord::petName)
                    .containsExactlyInAnyOrder("Bella", "Milo", "Rocky", "Luna");
            assertThat(records).allSatisfy(rec -> {
                assertThat(rec.diagnosis()).isNotBlank();
                assertThat(rec.treatment()).isNotBlank();
            });

            // A chart comes from a vet's peer and its appointment from a scheduler's, by two
            // gossip paths, so the front desk can hold a chart before the appointment behind it.
            measure("petclinic.appointments.first-four", () -> appointments(frontDesk).size() >= 4);
            Map<String, Appointment> appts = byPet(appointments(frontDesk));

            // The triage nurse assessed acuity from the reason for each visit; the
            // appointment carries it, since a scheduler's reduce consumed the triage.
            assertThat(appts.get("Rocky").acuity()).isEqualTo("EMERGENCY");
            assertThat(appts.get("Milo").acuity()).isEqualTo("URGENT");
            assertThat(appts.get("Bella").acuity()).isEqualTo("ROUTINE");
            assertThat(appts.get("Luna").acuity()).isEqualTo("ROUTINE");

            // The emergency and the urgent case both went to the on-call vet, at once.
            assertThat(appts.get("Rocky").vet()).isEqualTo(PetClinicFleet.ON_CALL);
            assertThat(appts.get("Rocky").slot()).isEqualTo("immediate");
            assertThat(appts.get("Milo").vet()).isEqualTo(PetClinicFleet.ON_CALL);
            assertThat(appts.get("Milo").slot()).isEqualTo("immediate");

            // The two routine visits went to the two different vets, at the first two slots.
            assertThat(List.of(appts.get("Bella").vet(), appts.get("Luna").vet()))
                    .containsExactlyInAnyOrderElementsOf(PetClinicFleet.VETS);
            assertThat(List.of(appts.get("Bella").slot(), appts.get("Luna").slot()))
                    .containsExactlyInAnyOrder("09:00", "09:30");

            // The vet on each chart is the vet a scheduler booked.
            for (VisitRecord rec : records) {
                assertThat(rec.vet()).isEqualTo(appts.get(rec.petName()).vet());
            }

            // One schedule: four folds into one book, two routine visits, two slots gone. The last
            // fold can reach the front desk after the charts do, so the book is awaited.
            measure("petclinic.slotbook.settle", () -> bookIs(frontDesk, new SlotBook(2, 2), 4));

            // The four arrived together, so one scheduler most likely booked them all while it held
            // the book. Walk-ins arrive a few seconds apart through the day, each a fresh race for
            // the book, until both schedulers have booked: two schedulers at work on one schedule.
            List<String> walkIns = new ArrayList<>();
            while (bookers(frontDesk).size() < 2 && walkIns.size() < MAX_WALK_INS) {
                // fm: not a wait: the gap shapes the workload, so each walk-in is a fresh race for the book
                Thread.sleep(WALK_IN_GAP.toMillis());
                int n = walkIns.size() + 1;
                String pet = "Walk-in-" + n;
                walkIns.add(pet);
                frontDesk.clinic().write(new VisitRequest("w-" + n, pet, "Owner " + n, "cat",
                        "routine nail trim"), Lease.of(Duration.ofHours(4)));
                int seen = 4 + n;
                measure("petclinic.walk-in.seen", () -> records(frontDesk).size() >= seen
                        && appointments(frontDesk).size() >= seen);
            }
            System.out.println("PETCLINIC-MEASURE walk-ins until both booked: " + walkIns.size()
                    + "; folds per scheduler " + foldsPerScheduler(frontDesk));
            Measure.record("petclinic.walk-in.until-both-booked", Unit.COUNT, Direction.LOWER, walkIns.size(),
                    Rec.with().kind(Kind.COUNT));
            assertThat(bookers(frontDesk)).as("both schedulers folded the one book")
                    .containsExactlyInAnyOrder("scheduler", "scheduler-2");

            // The first scheduler stops and the second carries on from the same book: the book, not
            // a scheduler's memory, says which slot is next. Close returns once the first scheduler
            // can fold nothing more (a take it had in flight stops at close), so the next visit is
            // written at once and only the second scheduler can book it.
            long closing = System.nanoTime();
            firstScheduler.close();
            double closedMillis = (System.nanoTime() - closing) / 1e6;
            System.out.println("PETCLINIC-MEASURE first scheduler closed in " + Math.round(closedMillis) + " ms");
            // fm: (a) a stop's drain, recorded; close returning at all is what the test relies on
            Measure.record("petclinic.stop.drain", Unit.MS, Direction.LOWER, closedMillis);
            subs.remove(firstScheduler);
            int nextSlot = 2 + walkIns.size();
            frontDesk.clinic().write(new VisitRequest("v-5", "Pip", "Eve", "cat", "routine dental check"),
                    Lease.of(Duration.ofHours(4)));
            int total = 5 + walkIns.size();
            measure("petclinic.handover.booked", () -> records(frontDesk).size() >= total && appointments(frontDesk).size() >= total);
            Appointment pip = byPet(appointments(frontDesk)).get("Pip");
            assertThat(pip.slot()).isEqualTo(PetClinicFleet.slotLabel(nextSlot));
            assertThat(pip.bookedBy()).isEqualTo("scheduler-2");

            // The first scheduler restarts. It sweeps the space when it binds, finds nothing to fold,
            // and leaves the book as the second scheduler left it.
            subs.add(PetClinicFleet.runScheduler(scheduler));

            // Exactly one schedule, everywhere: one book on every peer, folded once per visit, and
            // each visit booked once and seen once, no slot given twice, and no triage left over.
            SlotBook last = new SlotBook(nextSlot + 1, nextSlot + 1);
            List<String> pets = new ArrayList<>(List.of("Bella", "Milo", "Rocky", "Luna", "Pip"));
            pets.addAll(walkIns);
            List<String> slots = IntStream.rangeClosed(0, nextSlot).mapToObj(PetClinicFleet::slotLabel).toList();
            for (Peer peer : clinic) {
                measure("petclinic.day.settled", Params.of("peer", peer.name()), () -> bookIs(peer, last, total)
                        && appointments(peer).size() >= total && records(peer).size() >= total);
                List<Appointment> booked = appointments(peer);
                assertThat(booked).extracting(Appointment::petName).as("each visit booked once at " + peer.name())
                        .containsExactlyInAnyOrderElementsOf(pets);
                assertThat(records(peer)).extracting(VisitRecord::petName).as("each pet seen once at " + peer.name())
                        .containsExactlyInAnyOrderElementsOf(pets);
                assertThat(booked.stream().filter(a -> a.acuity().equals("ROUTINE")).map(Appointment::slot).toList())
                        .as("no slot booked twice, none skipped, at " + peer.name())
                        .containsExactlyInAnyOrderElementsOf(slots);
                assertThat(peer.clinic().readAll(Template.of(Triage.class), 100))
                        .as("every triage folded at " + peer.name()).isEmpty();
                assertThat(peer.clinic().readAll(Template.of(SlotBook.class), 100))
                        .as("one schedule at " + peer.name()).containsExactly(last);
            }
            System.out.println("PETCLINIC-MEASURE day: " + total + " visits, folds per scheduler "
                    + foldsPerScheduler(frontDesk));
        } finally {
            for (AutoCloseable sub : subs) {
                sub.close();
            }
            clinic.forEach(Peer::close);
        }
    }

    /**
     * A measured wait (srad/feature-measurements.md): polls the condition every 100 ms as the hand-written
     * wait did, records how long it took, and fails at the ceiling. The duration is printed too, so a run's
     * log still reads as a timeline.
     */
    private static void measure(String metric, BooleanSupplier condition) {
        measure(metric, Params.none(), condition);
    }

    private static void measure(String metric, Params params, BooleanSupplier condition) {
        // fm: (a) ceiling 60 s (a stopped scheduler's ticket can hold the book for its 30 s take lease)
        Measurement m = Measure.await(metric, CEILING, condition,
                Wait.with().params(params).poll(Duration.ofMillis(100)));
        System.out.println("PETCLINIC-MEASURE " + metric + (params.asMap().isEmpty() ? "" : " " + params)
                + " " + Math.round(m.value()) + " ms");
    }

    /** Whether the peer's newest slot book is the expected one, folded exactly {@code folds} times. */
    private static boolean bookIs(Peer peer, SlotBook expected, int folds) {
        return Reductions.current(peer.clinic(), SlotBook.class, PetClinicFleet.SLOT_BOOK, Reductions.GLOBAL_KEY)
                .map(book -> book.value().equals(expected) && Reductions.steps(book) == folds)
                .orElse(false);
    }

    private static List<Appointment> appointments(Peer peer) {
        return peer.clinic().readAll(Template.of(Appointment.class), 200);
    }

    private static List<VisitRecord> records(Peer peer) {
        return peer.clinic().readAll(Template.of(VisitRecord.class), 200);
    }

    private static Set<String> bookers(Peer peer) {
        return appointments(peer).stream().map(Appointment::bookedBy).collect(Collectors.toSet());
    }

    private static Map<String, Long> foldsPerScheduler(Peer peer) {
        return appointments(peer).stream()
                .collect(Collectors.groupingBy(Appointment::bookedBy, TreeMap::new, Collectors.counting()));
    }

    /** The appointments by pet; a pet booked twice collapses here, so the final checks count them. */
    private static Map<String, Appointment> byPet(List<Appointment> appointments) {
        return appointments.stream().collect(Collectors.toMap(Appointment::petName, a -> a, (a, b) -> a));
    }
}
