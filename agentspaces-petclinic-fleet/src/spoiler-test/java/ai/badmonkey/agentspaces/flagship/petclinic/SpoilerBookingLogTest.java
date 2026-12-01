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
import ai.badmonkey.agentspaces.api.entry.EntryId;
import ai.badmonkey.agentspaces.api.space.Lease;
import ai.badmonkey.agentspaces.api.space.TakenEntry;
import ai.badmonkey.agentspaces.api.space.Template;
import ai.badmonkey.agentspaces.common.id.PeerId;
import ai.badmonkey.agentspaces.flagship.petclinic.PetClinicFleet.Appointment;
import ai.badmonkey.agentspaces.flagship.petclinic.PetClinicFleet.Peer;
import ai.badmonkey.agentspaces.flagship.petclinic.PetClinicFleet.SlotBook;
import ai.badmonkey.agentspaces.flagship.petclinic.PetClinicFleet.Triage;
import ai.badmonkey.agentspaces.identity.PeerIdentity;
import ai.badmonkey.agentspaces.measure.Measure;
import ai.badmonkey.agentspaces.measure.Measurement;
import ai.badmonkey.agentspaces.measure.Params;
import ai.badmonkey.agentspaces.measure.Wait;
import ai.badmonkey.agentspaces.peering.node.PeerNode;
import ai.badmonkey.agentspaces.space.replicated.TakeClaim;
import ai.badmonkey.agentspaces.spoilers.Action;
import ai.badmonkey.agentspaces.spoilers.Ceiling;
import ai.badmonkey.agentspaces.spoilers.ItemKind;
import ai.badmonkey.agentspaces.spoilers.Script;
import ai.badmonkey.agentspaces.spoilers.ScriptRunner;
import ai.badmonkey.agentspaces.spoilers.Trigger;
import ai.badmonkey.agentspaces.spoilers.WireItems;
import ai.badmonkey.agentspaces.test.FrameItem;
import ai.badmonkey.agentspaces.test.LinkFilter;
import ai.badmonkey.agentspaces.test.LinkFrame;
import ai.badmonkey.agentspaces.test.SimNetwork;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;

import java.time.Duration;
import java.time.InstantSource;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;
import java.util.function.BooleanSupplier;
import java.util.stream.Collectors;
import java.util.stream.IntStream;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * The clinic's booking log under a scripted member (srad/spoiler-peers.md): the clinic's own peers and
 * schedulers, seated on the in-process fabric instead of TCP, with the frames that carry one member's claims
 * held at a named protocol step until a condition the honest members show. What load or repetition found at a
 * rate happens here in every run, in the order that once went wrong.
 *
 * <ul>
 *   <li><b>Renewal refused by log voters (SC-B2, spoiler form).</b> The holder renews at once, as an
 *       application does, and the script makes that renewal late: it reaches the rival voter only after the
 *       rival's log has applied the claim, the order in which a voter used to refuse it (fixed in the core
 *       2026-11-15, {@code ReplicatedSpace.mergeClaim}'s renewal exemption). {@code BookingLogRenewalTest} gets the
 *       same order over TCP by waiting before it renews; here the network makes it.</li>
 *   <li><b>A late slot (SC-B1, app form).</b> Two schedulers bound at once. Every frame into the first
 *       scheduler's peer that carries the second scheduler's claim or its ticket is held until the whole burst
 *       is folded, far past any settle window: under the clinic's {@code ORDERED} reduce the log alone decides
 *       who holds the book, so the late claims change nothing, and every slot is booked once. Under
 *       {@code LEASED} this delivery gave two schedulers the book at once and a slot booked twice (4 of 20 fleet
 *       runs before the clinic moved to {@code ORDERED}). The same scenario runs once with nothing held, as its
 *       negative control.</li>
 * </ul>
 *
 * <p>The fabric runs on the wall clock (the peers tick every 250 ms as on TCP), so each wait is a measured
 * wait under the ceiling policy of srad/feature-measurements.md, and each hold has a ceiling in wall
 * milliseconds.
 */
class SpoilerBookingLogTest {

    private static final Duration CEILING = Duration.ofSeconds(60);
    private static final Duration GOSSIP_TICK = Duration.ofMillis(250);

    // ------------------------------------------------------------------ SC-B2

    @Test
    @Timeout(240)
    void aRenewalTheNetworkDeliversAfterTheRivalsLogAppliedTheClaimKeepsTheTicket() throws Exception {
        SimNetwork network = new SimNetwork();
        Clinic clinic = Clinic.seat(network, "holder", "rival", "desk");
        Peer holder = clinic.peer("holder");
        Peer rival = clinic.peer("rival");
        ScriptRunner runner = null;
        Ticker ticker = null;
        try {
            await("petclinic.log.leader", clinic::everyVoterKnowsALeader);
            EntryId id = holder.clinic().write(new Triage("v-1", "Bella", "ROUTINE", "renewal probe"),
                    Lease.of(Duration.ofMinutes(10))).entryId();
            await("petclinic.triage.replicated",
                    () -> !rival.clinic().readAll(Template.of(Triage.class), 10).isEmpty());

            Set<EntryId> appliedAtRival = ConcurrentHashMap.newKeySet();
            AutoCloseable listener = rival.bookingLog().onCommitted((entryId, claim) -> appliedAtRival.add(entryId));
            AtomicBoolean renewed = new AtomicBoolean();
            // The script: every frame into the rival that carries a claim on the triage (a rumor, a pull answer or
            // a batch, whoever sends it) waits until the rival's own log has applied the claim and the holder has
            // renewed. So the renewal arrives after the log's decision, whatever the scheduler does.
            Script script = Script.of("holder").seed(7101)
                    .rule("hold-claims-into-rival")
                        .when(Trigger.frame().to("rival").item(ItemKind.CLAIM).id(id.toString()))
                        .act(Action.hold()).always()
                        .until(Trigger.counter("the rival's log applied the claim and the holder renewed",
                                () -> appliedAtRival.contains(id) && renewed.get() ? 1 : 0, 1))
                        .ceiling(Ceiling.millis(CEILING.toMillis()))
                    .build();
            runner = ScriptRunner.attach(network, InstantSource.system(), GOSSIP_TICK, PeerNode.ChannelAuth.SIGNED,
                    script);
            ticker = new Ticker(runner);

            // The holder takes through the log with a short lease and renews at once, as a fold that runs long does.
            Lease shortLease = Lease.of(Duration.ofSeconds(5));
            TakenEntry<Triage> held = holder.bookingLog().take(Template.of(Triage.class), shortLease,
                    Duration.ofSeconds(20)).orElseThrow();
            assertThat(held.entryId()).isEqualTo(id);
            await("petclinic.log.claim-applied", () -> appliedAtRival.contains(id));
            listener.close();
            long committedExpiry = rival.clinic().currentClaim(id).orElseThrow().expiresAtMillis();
            held.renew(Duration.ofMinutes(5));
            TakeClaim renewal = holder.clinic().currentClaim(id).orElseThrow();
            assertThat(renewal.expiresAtMillis()).as("the holder's replica keeps the renewal")
                    .isGreaterThan(committedExpiry + Duration.ofMinutes(4).toMillis());
            // The hold is real: the rival still has the expiry its log committed, not the renewal.
            assertThat(rival.clinic().currentClaim(id).orElseThrow().expiresAtMillis())
                    .as("the renewal is held from the rival").isEqualTo(committedExpiry);
            renewed.set(true);

            // Released after the log's decision, the renewal merges at every voter.
            await("petclinic.renewal.every-voter", () -> clinic.voters().stream().allMatch(p -> p.clinic()
                    .currentClaim(id).map(c -> c.expiresAtMillis() == renewal.expiresAtMillis()).orElse(false)));
            ScriptRunner.Report report = runner.finish();
            runner = null;
            assertThat(report.fired("hold-claims-into-rival")).as("the rule held the claim frames").isPositive();
            assertThat(report.releases()).as("what was held was released once the order was made")
                    .anySatisfy(r -> assertThat(r.frames()).isPositive());

            // Past the lease the log committed, every voter still holds the renewed claim, and the rival takes
            // nothing: its attempt spans the log's 3 s resubmit period.
            // fm: (a) the committed lease lapsing on the wall clock
            await("petclinic.renewal.past-committed", () -> System.currentTimeMillis() > committedExpiry + 1_000);
            for (Peer p : clinic.voters()) {
                TakeClaim seen = p.clinic().currentClaim(id).orElseThrow();
                assertThat(seen.holder()).as("the holder at " + p.name()).isEqualTo(renewal.holder());
                assertThat(seen.epoch()).as("the epoch at " + p.name()).isEqualTo(renewal.epoch());
                assertThat(seen.expiresAtMillis()).as("the renewed expiry at " + p.name())
                        .isEqualTo(renewal.expiresAtMillis());
            }
            assertThat(rival.bookingLog().take(Template.of(Triage.class), shortLease, Duration.ofSeconds(5)))
                    .as("the rival takes nothing under the renewed lease").isEmpty();

            // The rival's log path is live: a free triage it does take.
            holder.clinic().write(new Triage("v-2", "Pip", "ROUTINE", "liveness probe"),
                    Lease.of(Duration.ofMinutes(10)));
            await("petclinic.triage.replicated",
                    () -> !rival.clinic().readAll(Template.of(Triage.class), 10).isEmpty());
            TakenEntry<Triage> second = rival.bookingLog().take(Template.of(Triage.class), shortLease,
                    Duration.ofSeconds(20)).orElseThrow();
            assertThat(second.entry().requestId()).isEqualTo("v-2");
            held.renew(Duration.ofMinutes(5));
            holder.clinic().complete(held);
            rival.clinic().complete(second);
            EntryId secondId = second.entryId();
            await("petclinic.completion.every-voter", () -> clinic.voters().stream().allMatch(p ->
                    p.clinic().signedState(id).map(s -> s.completed()).orElse(false)
                            && p.clinic().signedState(secondId).map(s -> s.completed()).orElse(false)));
        } finally {
            if (ticker != null) {
                ticker.close();
            }
            if (runner != null) {
                runner.close();
            }
            clinic.close();
        }
    }

    // ------------------------------------------------------------------ SC-B1

    /** Six walk-ins at once: enough folds that both schedulers ask for the book while the first holds it. */
    private static final int BURST = 6;

    @Test
    @Timeout(300)
    void theSecondSchedulersClaimsHeldPastTheBurstLeaveOneBookAndEverySlotBookedOnce() throws Exception {
        lateSlot(true);
    }

    @Test
    @Timeout(300)
    void negativeControlWithNothingHeldTheBurstLeavesOneBook() throws Exception {
        lateSlot(false);
    }

    private static void lateSlot(boolean spoil) throws Exception {
        SimNetwork network = new SimNetwork();
        Clinic clinic = Clinic.seat(network, "first", "second", "desk");
        Peer first = clinic.peer("first");
        Peer second = clinic.peer("second");
        Peer desk = clinic.peer("desk");
        List<AutoCloseable> schedulers = new ArrayList<>();
        HoldRivalClaims hold = null;
        try {
            await("petclinic.log.leader", clinic::everyVoterKnowsALeader);
            if (spoil) {
                hold = new HoldRivalClaims(network, "first", first.identity().peerId(), second.identity().peerId());
            }
            schedulers.add(PetClinicFleet.runScheduler(first));
            schedulers.add(PetClinicFleet.runScheduler(second));
            for (int i = 1; i <= BURST; i++) {
                desk.clinic().write(new Triage("w-" + i, "Walk-in-" + i, "ROUTINE", "routine nail trim"),
                        Lease.of(Duration.ofHours(1)));
            }
            Params mode = Params.of("hold", spoil ? "rival-claims" : "none");
            // The burst is folded, as the desk sees it; the desk's links are never held.
            await("petclinic.slotbook.burst", mode, () -> folds(desk) >= BURST);
            if (hold != null) {
                int heldFrames = hold.release();
                System.out.println("PETCLINIC-SPOILER held " + heldFrames + " frame(s) into first carrying the"
                        + " second scheduler's claims or ticket; released after " + BURST + " folds");
                assertThat(heldFrames).as("the second scheduler's claims were held (vacuity)").isPositive();
                // Contention, not a quiet run: the first scheduler asked for the book (wrote its own ticket) while
                // the second's claims were held from it.
                assertThat(hold.contenderTickets()).as("the first scheduler asked for the book meanwhile").isPositive();
            }

            // One schedule, everywhere: one book folded once per triage, each walk-in booked once, the slots
            // 09:00 onwards each given once, and no triage left.
            SlotBook last = new SlotBook(BURST, BURST);
            List<String> pets = IntStream.rangeClosed(1, BURST).mapToObj(i -> "Walk-in-" + i).toList();
            List<String> slots = IntStream.range(0, BURST).mapToObj(PetClinicFleet::slotLabel).toList();
            for (Peer peer : clinic.all()) {
                await("petclinic.day.settled", Params.of("peer", peer.name(), "hold", spoil ? "rival-claims" : "none"),
                        () -> bookIs(peer, last, BURST) && appointments(peer).size() >= BURST);
                List<Appointment> booked = appointments(peer);
                assertThat(booked).extracting(Appointment::petName).as("each visit booked once at " + peer.name())
                        .containsExactlyInAnyOrderElementsOf(pets);
                assertThat(booked).extracting(Appointment::slot).as("no slot booked twice at " + peer.name())
                        .containsExactlyInAnyOrderElementsOf(slots);
                assertThat(peer.clinic().readAll(Template.of(Triage.class), 100))
                        .as("every triage folded at " + peer.name()).isEmpty();
                assertThat(peer.clinic().readAll(Template.of(SlotBook.class), 100))
                        .as("one schedule at " + peer.name()).containsExactly(last);
            }
            System.out.println("PETCLINIC-SPOILER folds per scheduler " + appointments(desk).stream()
                    .collect(Collectors.groupingBy(Appointment::bookedBy, Collectors.counting())));
        } finally {
            for (AutoCloseable s : schedulers) {
                s.close();
            }
            if (hold != null) {
                hold.release();
            }
            clinic.close();
        }
    }

    /**
     * Holds every frame into one peer that carries a rival's claim or its join ticket. The 0.7.0 matcher names
     * an item by kind and entry id, not by its holder or issuer, and here the entries (the tickets, the triages
     * the rival claims) are not known when the script starts; so this rule reads the decoded items itself, on
     * the same fabric filter and decoder the script runner uses.
     */
    private static final class HoldRivalClaims implements LinkFilter {
        private static final String GATE = "rival-claims";
        private final SimNetwork network;
        private final String into;
        private final String rival;
        private final String self;
        private final AtomicInteger held = new AtomicInteger();
        private final AtomicInteger contenderTickets = new AtomicInteger();
        private final AtomicBoolean released = new AtomicBoolean();
        private final AutoCloseable filter;

        HoldRivalClaims(SimNetwork network, String into, PeerId self, PeerId rival) {
            this.network = network;
            this.into = into;
            this.self = self.toString();
            this.rival = rival.toString();
            network.decoders(null, new WireItems());
            this.filter = network.filter(null, null, this);
        }

        @Override
        public Verdict decide(LinkFrame frame) {
            if (released.get()) {
                return Verdict.pass();
            }
            if (into.equals(frame.from())) {
                if (frame.items().stream().anyMatch(item -> isTicket(item, self))) {
                    contenderTickets.incrementAndGet();
                }
                return Verdict.pass();
            }
            if (!into.equals(frame.to())) {
                return Verdict.pass();
            }
            for (FrameItem item : frame.items()) {
                boolean rivalClaim = ItemKind.CLAIM.name().equals(item.type())
                        && rival.equals(item.attribute("holderPeer"));
                if (rivalClaim || isTicket(item, rival)) {
                    held.incrementAndGet();
                    return Verdict.hold(GATE);
                }
            }
            return Verdict.pass();
        }

        private static boolean isTicket(FrameItem item, String issuer) {
            return ItemKind.STATE.name().equals(item.type()) && issuer.equals(item.attribute("issuerPeer"))
                    && String.valueOf(item.attribute("type")).contains("JoinTicket");
        }

        /** Frames the held peer sent that carry its own ticket: it asked for the book. */
        int contenderTickets() {
            return contenderTickets.get();
        }

        /** Stops holding and delivers what was held, in the order it was sent; returns how many frames were held. */
        int release() throws Exception {
            if (released.compareAndSet(false, true)) {
                network.releaseGate(GATE, SimNetwork.Order.FIFO, 0);
                filter.close();
            }
            return held.get();
        }
    }

    // ------------------------------------------------------------------ the fleet

    /** Three voters of the booking log on the in-process fabric, seated through the clinic's own assembly. */
    private record Clinic(List<Peer> all) {

        static Clinic seat(SimNetwork network, String... names) throws Exception {
            List<PeerIdentity> ids = new ArrayList<>();
            for (int i = 0; i < names.length; i++) {
                ids.add(PeerIdentity.generate());
            }
            List<PeerId> voters = ids.stream().map(PeerIdentity::peerId).toList();
            // The last name seeds the others, as the front desk does over TCP.
            String seed = names[names.length - 1];
            List<Peer> peers = new ArrayList<>();
            peers.add(PetClinicFleet.startPeer(ids.get(names.length - 1), seed, network.register(seed), seed, null,
                    voters));
            for (int i = 0; i < names.length - 1; i++) {
                peers.add(PetClinicFleet.startPeer(ids.get(i), names[i], network.register(names[i]), names[i], seed,
                        voters));
            }
            return new Clinic(peers);
        }

        Peer peer(String name) {
            return all.stream().filter(p -> p.name().equals(name)).findFirst().orElseThrow();
        }

        List<Peer> voters() {
            return all;
        }

        boolean everyVoterKnowsALeader() {
            return all.stream().allMatch(p -> p.bookingLog().raft().leader().isPresent());
        }

        void close() {
            all.forEach(Peer::close);
        }
    }

    /** Ticks the script on the wall clock, for its counter releases and its ceilings. */
    private static final class Ticker implements AutoCloseable {
        private final ScheduledExecutorService executor = Executors.newSingleThreadScheduledExecutor(r -> {
            Thread t = new Thread(r, "spoiler-ticker");
            t.setDaemon(true);
            return t;
        });
        private final AtomicReference<Throwable> failure = new AtomicReference<>();

        Ticker(ScriptRunner runner) {
            executor.scheduleWithFixedDelay(() -> {
                try {
                    runner.tick();
                } catch (Throwable t) {
                    // a passed ceiling: the runner records it, and finish() fails with it
                    failure.compareAndSet(null, t);
                }
            }, 50, 50, TimeUnit.MILLISECONDS);
        }

        @Override
        public void close() throws InterruptedException {
            executor.shutdownNow();
            executor.awaitTermination(5, TimeUnit.SECONDS);
            Throwable t = failure.get();
            if (t != null) {
                System.out.println("PETCLINIC-SPOILER the ticker saw: " + t);
            }
        }
    }

    // ------------------------------------------------------------------ reads and waits

    private static long folds(Peer peer) {
        return Reductions.current(peer.clinic(), SlotBook.class, PetClinicFleet.SLOT_BOOK, Reductions.GLOBAL_KEY)
                .map(Reductions::steps).orElse(0L);
    }

    private static boolean bookIs(Peer peer, SlotBook expected, int folds) {
        return Reductions.current(peer.clinic(), SlotBook.class, PetClinicFleet.SLOT_BOOK, Reductions.GLOBAL_KEY)
                .map(book -> book.value().equals(expected) && Reductions.steps(book) == folds)
                .orElse(false);
    }

    private static List<Appointment> appointments(Peer peer) {
        return peer.clinic().readAll(Template.of(Appointment.class), 200);
    }

    private static void await(String metric, BooleanSupplier condition) {
        await(metric, Params.none(), condition);
    }

    /** A measured wait: polls every 100 ms, records how long it took, fails at the ceiling. */
    private static void await(String metric, Params params, BooleanSupplier condition) {
        // fm: (a) ceiling 60 s (policy; a stalled ticket would hold the book for its 30 s lease)
        Measurement m = Measure.await(metric, CEILING, condition,
                Wait.with().params(params).poll(Duration.ofMillis(100)));
        System.out.println("PETCLINIC-MEASURE " + metric + (params.asMap().isEmpty() ? "" : " " + params) + " "
                + Math.round(m.value()) + " ms");
    }
}
