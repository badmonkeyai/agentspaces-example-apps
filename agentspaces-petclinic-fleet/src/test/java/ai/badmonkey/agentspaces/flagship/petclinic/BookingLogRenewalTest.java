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

import ai.badmonkey.agentspaces.api.entry.EntryId;
import ai.badmonkey.agentspaces.api.space.Lease;
import ai.badmonkey.agentspaces.api.space.TakenEntry;
import ai.badmonkey.agentspaces.api.space.Template;
import ai.badmonkey.agentspaces.common.id.PeerId;
import ai.badmonkey.agentspaces.flagship.petclinic.PetClinicFleet.Peer;
import ai.badmonkey.agentspaces.flagship.petclinic.PetClinicFleet.Triage;
import ai.badmonkey.agentspaces.identity.PeerIdentity;
import ai.badmonkey.agentspaces.measure.Measure;
import ai.badmonkey.agentspaces.measure.Measurement;
import ai.badmonkey.agentspaces.measure.Wait;
import ai.badmonkey.agentspaces.space.replicated.TakeClaim;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;

import java.io.IOException;
import java.net.ServerSocket;
import java.time.Duration;
import java.util.List;
import java.util.Optional;
import java.util.function.BooleanSupplier;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * The booking log keeps a renewed ticket at every voter (the core defect the clinic exposed,
 * 2026-11-15, now fixed).
 *
 * <p>A take through the ordered log is renewed like any take. Before the fix, a voter whose log had
 * already applied the claim refused the renewal: {@code ReplicatedSpace.mergeClaim} dropped every
 * gossip claim at or below the epoch the log decided unless it was identical to the one held (the
 * QA4 A4-5 rule, meant for rival claims), and a renewal is the same holder, stamp, and epoch with a
 * later expiry. That voter kept the expiry it last merged, and once it passed there a rival on that
 * voter took the entry through the log while the holder still held it. For the clinic that was the
 * slot book's ticket: a scheduler folding for longer than the 30 s take lease lost the ticket on the
 * other voters mid-burst, and a slot could be booked twice.
 *
 * <p>The core now merges the decided holder's renewal (same claim, later expiry) and still refuses
 * anything else at the decided epoch. This test sends the renewal only after the rival's own log has
 * applied the claim, the order in which it was refused, and asserts that it reaches every voter and
 * that the rival takes nothing while the renewed lease runs, past the lease the log committed. A
 * second triage the rival does take shows its log path was live, so the empty take is the lease's
 * verdict.
 */
class BookingLogRenewalTest {

    private static final Duration CEILING = Duration.ofSeconds(30);

    private static int freePort() throws IOException {
        try (ServerSocket socket = new ServerSocket(0, 50, java.net.InetAddress.getLoopbackAddress())) {
            return socket.getLocalPort();
        }
    }

    @Test
    @Timeout(180)
    void aRenewalOfALogDecidedTakeReachesEveryVoter() throws Exception {
        PeerIdentity aId = PeerIdentity.generate();
        PeerIdentity bId = PeerIdentity.generate();
        PeerIdentity cId = PeerIdentity.generate();
        List<PeerId> voters = List.of(aId.peerId(), bId.peerId(), cId.peerId());
        int seed = freePort();
        Peer a = PetClinicFleet.startPeer(aId, "scheduler", seed, 0, voters);
        Peer b = PetClinicFleet.startPeer(bId, "scheduler-2", freePort(), seed, voters);
        Peer c = PetClinicFleet.startPeer(cId, "front-desk", freePort(), seed, voters);
        List<Peer> all = List.of(a, b, c);
        try {
            await("petclinic.log.leader",
                    () -> all.stream().allMatch(p -> p.bookingLog().raft().leader().isPresent()));
            Triage triage = new Triage("v-1", "Bella", "ROUTINE", "renewal probe");
            a.clinic().write(triage, Lease.of(Duration.ofMinutes(10)));
            await("petclinic.triage.replicated",
                    () -> !b.clinic().readAll(Template.of(Triage.class), 10).isEmpty());

            // The holder takes through the log with a short lease, then renews it for five minutes once
            // the rival's own log has applied the claim: the order in which the renewal used to be refused.
            java.util.Set<EntryId> appliedAtRival = java.util.concurrent.ConcurrentHashMap.newKeySet();
            AutoCloseable listener = b.bookingLog().onCommitted((entryId, claim) -> appliedAtRival.add(entryId));
            Lease shortLease = Lease.of(Duration.ofSeconds(5));
            TakenEntry<Triage> held = a.bookingLog().take(Template.of(Triage.class), shortLease,
                    Duration.ofSeconds(20)).orElseThrow();
            EntryId id = held.entryId();
            await("petclinic.log.claim-applied", () -> appliedAtRival.contains(id));
            listener.close();
            long committedExpiry = b.clinic().currentClaim(id).orElseThrow().expiresAtMillis();
            held.renew(Duration.ofMinutes(5));
            TakeClaim renewed = a.clinic().currentClaim(id).orElseThrow();
            assertThat(renewed.expiresAtMillis()).as("the holder's replica keeps the renewal")
                    .isGreaterThan(committedExpiry + Duration.ofMinutes(4).toMillis());

            await("petclinic.renewal.every-voter", () -> all.stream().allMatch(p -> p.clinic().currentClaim(id)
                    .map(claim -> claim.expiresAtMillis() == renewed.expiresAtMillis()).orElse(false)));

            // Past the lease the log committed, every voter still holds the holder's renewed claim.
            // fm: (a) the committed lease lapsing on the wall clock; a lapse, so it is waited on, not slept past
            await("petclinic.renewal.past-committed", () -> System.currentTimeMillis() > committedExpiry + 1_000);
            assertThat(System.currentTimeMillis()).as("the committed lease has passed")
                    .isGreaterThan(committedExpiry);
            for (Peer p : all) {
                TakeClaim seen = p.clinic().currentClaim(id).orElseThrow();
                assertThat(seen.holder()).as("the holder at " + p.name()).isEqualTo(renewed.holder());
                assertThat(seen.epoch()).as("the epoch at " + p.name()).isEqualTo(renewed.epoch());
                assertThat(seen.expiresAtMillis()).as("the renewed expiry at " + p.name())
                        .isEqualTo(renewed.expiresAtMillis());
            }

            // So the rival takes nothing while the renewed lease runs: its attempt spans the log's 3 s
            // resubmit period, and it never sees the held triage as takeable.
            long rivalStart = System.nanoTime();
            Optional<TakenEntry<Triage>> rival = b.bookingLog().take(Template.of(Triage.class), shortLease,
                    Duration.ofSeconds(5));
            System.out.println("PETCLINIC-MEASURE the rival's empty take "
                    + (System.nanoTime() - rivalStart) / 1_000_000 + " ms");
            assertThat(rival).as("the rival takes nothing under a renewed lease").isEmpty();

            // The rival's log path is live: a second triage it does take, and it is not the held one.
            a.clinic().write(new Triage("v-2", "Pip", "ROUTINE", "liveness probe"), Lease.of(Duration.ofMinutes(10)));
            await("petclinic.triage.replicated",
                    () -> !b.clinic().readAll(Template.of(Triage.class), 10).isEmpty());
            TakenEntry<Triage> second = b.bookingLog().take(Template.of(Triage.class), shortLease,
                    Duration.ofSeconds(20)).orElseThrow();
            assertThat(second.entryId()).as("the rival takes only the free triage").isNotEqualTo(id);
            assertThat(second.entry().requestId()).isEqualTo("v-2");

            // The holder still holds its ticket: it renews again, completes, and the triage is gone everywhere.
            held.renew(Duration.ofMinutes(5));
            a.clinic().complete(held);
            b.clinic().complete(second);
            // A held entry is invisible to a read already, so the drain is judged by each voter's state.
            EntryId secondId = second.entryId();
            await("petclinic.completion.every-voter", () -> all.stream().allMatch(p ->
                    p.clinic().signedState(id).map(state -> state.completed()).orElse(false)
                            && p.clinic().signedState(secondId).map(state -> state.completed()).orElse(false)));
        } finally {
            all.forEach(Peer::close);
        }
    }

    /** A measured wait: polls every 100 ms, records how long it took, fails at the ceiling. */
    private static void await(String metric, BooleanSupplier condition) {
        // fm: (a) ceiling 30 s (policy)
        Measurement m = Measure.await(metric, CEILING, condition, Wait.with().poll(Duration.ofMillis(100)));
        System.out.println("PETCLINIC-MEASURE " + metric + " " + Math.round(m.value()) + " ms");
    }
}
