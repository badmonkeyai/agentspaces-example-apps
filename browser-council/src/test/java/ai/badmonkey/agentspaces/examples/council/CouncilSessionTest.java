/*
 * Copyright 2026 Bad Monkey, Inc.
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *     http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */
package ai.badmonkey.agentspaces.examples.council;

import ai.badmonkey.agentspaces.api.ad.AssetCard;
import ai.badmonkey.agentspaces.api.space.Space;
import ai.badmonkey.agentspaces.api.space.SpaceEvent;
import ai.badmonkey.agentspaces.api.space.Subscription;
import ai.badmonkey.agentspaces.api.space.Lease;
import ai.badmonkey.agentspaces.api.space.Template;
import ai.badmonkey.agentspaces.capabilities.vote.VoteCapability;
import ai.badmonkey.agentspaces.common.id.GroupId;
import ai.badmonkey.agentspaces.common.id.PeerId;
import ai.badmonkey.agentspaces.connect.AssetInvocations;
import ai.badmonkey.agentspaces.connect.AssetInvocations.AssetInvocation;
import ai.badmonkey.agentspaces.connect.AssetInvocations.AssetInvocationResult;
import ai.badmonkey.agentspaces.examples.council.Council.ArchiveReceipt;
import ai.badmonkey.agentspaces.examples.council.Council.FloorSpeech;
import ai.badmonkey.agentspaces.examples.council.Council.Minute;
import ai.badmonkey.agentspaces.examples.council.Council.Motion;
import ai.badmonkey.agentspaces.examples.council.CouncilFleet.Fleet;
import ai.badmonkey.agentspaces.examples.council.CouncilFleet.Gallery;
import ai.badmonkey.agentspaces.examples.council.CouncilFleet.Keys;
import ai.badmonkey.agentspaces.examples.council.CouncilFleet.Paths;
import ai.badmonkey.agentspaces.examples.council.CouncilFleet.Ports;
import ai.badmonkey.agentspaces.examples.council.CouncilFleet.Worker;
import ai.badmonkey.agentspaces.peering.node.PeerNode;
import ai.badmonkey.agentspaces.space.replicated.TakeClaim;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Assumptions;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.ai.chat.model.ChatModel;

import java.nio.file.Path;
import java.time.Duration;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicReference;

import static ai.badmonkey.agentspaces.api.space.Matchers.eq;
import static ai.badmonkey.agentspaces.examples.council.CouncilFleet.all;
import static ai.badmonkey.agentspaces.examples.council.CouncilFleet.await;
import static ai.badmonkey.agentspaces.examples.council.CouncilFleet.first;
import static org.assertj.core.api.Assertions.assertThat;

/**
 * The whole session, headless (srad/agentspaces-js.md JS-K-06, JS-Q-USA-01): the two Java peers,
 * the gallery as a visitor page over {@code wss}, the Citizen's resident tab, the Node clerk on
 * the minutes' ordered log, the Archive on workerd, and the caucus over {@code webrtc} through
 * the Speaker's relay. The slate is put in two halves; the leading clerk is killed between them;
 * every decision is minuted exactly once and recorded in the Hansard once, a retry forced on the
 * last one while its invocation is in flight. Needs Node, the built TypeScript workspace,
 * Playwright's Chromium, esbuild, and workerd; skipped otherwise unless
 * {@code -Dcouncil.required=true}.
 */
class CouncilSessionTest {

    private static final ObjectMapper JSON = new ObjectMapper();

    @TempDir
    Path tmp;

    private static void require(boolean condition, String why) {
        if (Boolean.getBoolean("council.required")) {
            assertThat(condition).as(why).isTrue();
        }
        Assumptions.assumeTrue(condition, why);
    }

    private static JsonNode json(String line) throws Exception {
        return JSON.readTree(line);
    }

    @Test
    @Timeout(900)
    void theCommitteeSitsAcrossBrowsersANodeClerkAndWorkerdAndMinutesEveryDecisionOnce() throws Exception {
        require(Paths.missing() == null, "the TypeScript workspace is built and Playwright and esbuild are installed: " + Paths.missing());
        require(Paths.workerdPresent(), "workerd is installed in " + Paths.TS_ROOT);
        assertThat(Senators.SCRIPTED.stream().filter(Senators.Rule::votes).count() + Personas.PERSONAS.size())
                .as("the roster matches the quorum constant").isEqualTo(Council.JAVA_VOTERS);
        long t0 = System.nanoTime();
        Ports ports = Ports.free();
        Keys keys = Keys.under(tmp.resolve("keys"));
        CouncilFleet.buildSite();
        PeerId nodeClerk = CouncilFleet.clerkId(keys);
        List<String> origins = List.of("http://127.0.0.1:" + ports.gallery());
        System.out.println("  ports " + ports + "; speaker " + keys.speaker().peerId().value().substring(0, 8)
                + ", floor " + keys.floor().peerId().value().substring(0, 8) + ", node clerk " + nodeClerk.value().substring(0, 8)
                + ", citizen " + keys.citizen().peerId().value().substring(0, 8));

        try (Gallery gallery = Gallery.serve(ports.gallery(), ports, keys);
             Fleet fleet = Fleet.start(ports, keys, nodeClerk, false, origins);
             Worker clerk = CouncilFleet.startClerk(ports, keys);
             Worker archive = CouncilFleet.startArchive(fleet.groupId(), ports, tmp.resolve("archive"), 800);
             Worker browsers = CouncilFleet.startBrowsers(ports, List.of("gallery", "resident", "caucus"), 800)) {
            long tFleet = System.nanoTime();
            GroupId groupId = fleet.groupId();
            PeerNode speaker = fleet.node(CouncilFleet.SPEAKER);

            // The Node clerk is admitted, the Floor peer starts dialing it and the Speaker, then the
            // desk forms with the Node clerk holding the gavel first.
            assertThat(await(() -> fleet.group(CouncilFleet.SPEAKER).runtime().membership().member(nodeClerk),
                    Duration.ofSeconds(60))).as("the Node clerk joined\n" + String.join("\n", clerk.lines)).isPresent();
            fleet.startFloor(nodeClerk, false, origins);
            fleet.seatClerks(nodeClerk, Duration.ofSeconds(60));
            Optional<PeerId> leader = await(fleet::leader, Duration.ofSeconds(30));
            assertThat(leader).as("the minutes' log has a leader").isPresent();
            System.out.println("  desk formed in " + ms(tFleet) + " ms; the gavel is with "
                    + (leader.get().equals(nodeClerk) ? "the Node clerk" : leader.get().value().substring(0, 8)));

            // Stage 1 (SRAD 7.3 phase 2): the gallery joined over wss and its session is established.
            JsonNode galleryUp = json(browsers.await(line -> line.contains("\"event\":\"gallery\""), Duration.ofSeconds(120)));
            assertThat(galleryUp.path("error").isNull()).as(galleryUp.toString()).isTrue();
            assertThat(galleryUp.path("status").path("scheme").asText()).isEqualTo("wss");
            assertThat(galleryUp.path("status").path("sessionFramesSent").asLong()).as("session attestation ran").isPositive();
            assertThat(galleryUp.path("status").path("connected").asBoolean()).isTrue();

            // The Citizen's resident tab is seated under the identity the vote grant names.
            JsonNode resident = json(browsers.await(line -> line.contains("\"event\":\"resident\""), Duration.ofSeconds(120)));
            assertThat(resident.path("error").isNull()).as(resident.toString()).isTrue();
            assertThat(resident.path("peerId").asText()).isEqualTo(keys.citizen().peerId().value());

            // Stage 3 (phase 5): the Archive is up on workerd, connected to the Speaker's ws listener, its cards published.
            JsonNode archiveUp = json(archive.await(line -> line.contains("\"event\":\"up\"") || line.contains("\"event\":\"error\""),
                    Duration.ofSeconds(120)));
            assertThat(archiveUp.path("event").asText()).as(archiveUp.toString()).isEqualTo("up");
            assertThat(archiveUp.path("connected").asBoolean()).as(archiveUp.toString()).isTrue();
            Parliamentarian parliamentarian = fleet.peer(CouncilFleet.FLOOR).getBean(Parliamentarian.class);
            Optional<AssetCard> hansard = await(parliamentarian::hansardCard, Duration.ofSeconds(60));
            assertThat(hansard).as("the Hansard card arrived\n" + String.join("\n", archive.lines)).isPresent();
            assertThat(hansard.get().uri()).isEqualTo("workers://archive/do/Hansard");
            assertThat(AssetInvocations.invokeOps(hansard.get())).containsExactly(Parliamentarian.RECORD);
            assertThat(fleet.group(CouncilFleet.FLOOR).discovery().find(AssetCard.class,
                    card -> card.asset().equals(Parliamentarian.PRECEDENTS))).as("the precedents card").isNotEmpty();

            // Stage 4 (phase 6): the caucus opened a direct webrtc channel through the Speaker's relay.
            JsonNode caucus = json(browsers.await(line -> line.contains("\"event\":\"caucus\""), Duration.ofSeconds(150)));
            assertThat(caucus.path("ok").asBoolean()).as(caucus.toString()).isTrue();
            PeerId dialer = PeerId.of(caucus.path("dialer").path("peerId").asText());
            PeerId acceptor = PeerId.of(caucus.path("acceptor").path("peerId").asText());
            // The signalling (offer, answer, trickled candidates) crossed the relay. The Floor peer has
            // no direct link to the pages, so its membership gossip to them crosses the relay too (one
            // hop, JS-W-11); the counters are per target, so the pages' own traffic is isolated by
            // comparison: a quiet window, then the same window around a burst of whip notes. Fifty
            // frames cross the direct channel; the relay sees none of them.
            long signalled = relayed(speaker.relayStats(groupId), dialer) + relayed(speaker.relayStats(groupId), acceptor);
            assertThat(signalled).as("the offer, answer, and candidates were relayed: " + speaker.relayStats(groupId)).isPositive();
            Duration window = Duration.ofSeconds(3);
            long quietStart = relayed(speaker.relayStats(groupId), dialer) + relayed(speaker.relayStats(groupId), acceptor);
            Thread.sleep(window.toMillis());
            long quiet = relayed(speaker.relayStats(groupId), dialer) + relayed(speaker.relayStats(groupId), acceptor) - quietStart;
            long burstStart = relayed(speaker.relayStats(groupId), dialer) + relayed(speaker.relayStats(groupId), acceptor);
            long tBurst = System.nanoTime();
            browsers.send("notes 25");
            JsonNode notes = json(browsers.await(line -> line.contains("\"event\":\"notes\""), Duration.ofSeconds(60)));
            assertThat(notes.path("echoed").asInt()).as(notes.toString()).isEqualTo(25);
            long burstMillis = ms(tBurst);
            long burst = relayed(speaker.relayStats(groupId), dialer) + relayed(speaker.relayStats(groupId), acceptor) - burstStart;
            assertThat(burst).as("the fifty note frames did not cross the relay (" + burst + " relayed frames in the " + burstMillis
                    + " ms the burst took; " + quiet + " background frames in a quiet " + window.toSeconds() + " s window)")
                    .isLessThan(50).isLessThanOrEqualTo(5);
            System.out.println("  stage 1, 3, 4 up in " + ms(tFleet) + " ms; relay frames for the caucus pages: " + signalled
                    + " signalling, then " + quiet + " background in a quiet " + window.toSeconds() + " s window and " + burst
                    + " in the " + burstMillis + " ms of 25 notes and 25 echoes");

            // Stage 2 (phase 4), the session: the first half of the slate, each motion minuted and archived.
            long tSession = System.nanoTime();
            List<Motion> slate = Council.slate();
            Space minutes = fleet.space(Council.MINUTES);
            for (Motion motion : slate.subList(0, 5)) {
                sit(fleet, minutes, motion);
            }
            System.out.println("  first half minuted in " + ms(tSession) + " ms");

            // The leader dies mid-session: the Node clerk's process is killed, or the Floor peer is
            // closed and brought back on its keystore and durable log (its senators return with it;
            // the Speaker's peer is the seed and was seated last so it never leads first).
            Optional<PeerId> leading = await(fleet::leader, Duration.ofSeconds(30));
            assertThat(leading).isPresent();
            assertThat(leading.get()).as("the Speaker's peer never holds the gavel first").isNotEqualTo(keys.speaker().peerId());
            long tKill = System.nanoTime();
            String killed;
            if (leading.get().equals(nodeClerk)) {
                clerk.process.destroyForcibly();
                assertThat(clerk.process.waitFor(15, TimeUnit.SECONDS)).isTrue();
                killed = "the Node clerk";
            } else {
                fleet.restart(CouncilFleet.FLOOR, nodeClerk, origins, false);
                assertThat(await(() -> fleet.group(CouncilFleet.SPEAKER).runtime().membership().member(keys.floor().peerId()),
                        Duration.ofSeconds(60))).as("the Floor peer rejoined").isPresent();
                killed = "the Floor clerk, restarted";
            }
            Optional<PeerId> successor = await(() -> fleet.leader().filter(id -> !id.equals(leading.get())
                    || killed.startsWith("the Floor")), Duration.ofSeconds(90));
            assertThat(successor).as("the survivors elected a leader").isPresent();
            System.out.println("  killed " + killed + " (" + leading.get().value().substring(0, 8) + "); "
                    + successor.get().value().substring(0, 8) + " leads after " + ms(tKill) + " ms");
            if (killed.startsWith("the Floor")) {
                Thread.sleep(2000); // the restarted senators' subscriptions settle before the next motion
            }

            // The second half through the new leader; on the last motion, a retry is forced while
            // the Parliamentarian's invocation is in flight.
            Space data = fleet.space(Council.DATA);
            String lastId = slate.get(slate.size() - 1).motionId();
            CompletableFuture<AssetInvocationResult> forced = new CompletableFuture<>();
            AtomicReference<Subscription> watching = new AtomicReference<>();
            java.util.concurrent.atomic.AtomicBoolean fired = new java.util.concurrent.atomic.AtomicBoolean();
            watching.set(data.notify(Template.of(AssetInvocation.class)
                    .where("invocationId", eq(Parliamentarian.invocationIdOf(lastId))), event -> {
                // Once, on the Parliamentarian's own invocation (the retry below is a write of the same id too).
                if (event.kind() == SpaceEvent.Kind.WRITTEN && event.issuer().peer().equals(keys.floor().peerId())
                        && fired.compareAndSet(false, true)) {
                    AssetInvocation seen = event.entry();
                    AssetInvocations.retry(data, hansard.get(), new AssetInvocation(seen.v(), seen.asset(), seen.operation(),
                            seen.params(), seen.invocationId()), Duration.ofSeconds(30)).whenComplete((result, error) -> {
                        if (error != null) {
                            forced.completeExceptionally(error);
                        } else {
                            forced.complete(result);
                        }
                    });
                }
            }, Lease.of(Duration.ofMinutes(10))));
            for (Motion motion : slate.subList(5, slate.size() - 1)) {
                sit(fleet, minutes, motion);
            }
            Motion last = slate.get(slate.size() - 1);
            fleet.table(last);
            assertThat(await(() -> first(minutes, Minute.class, lastId), Duration.ofSeconds(120))).as(lastId + " minuted").isPresent();
            Optional<ArchiveReceipt> lastArchived = await(() -> first(minutes, ArchiveReceipt.class, lastId), Duration.ofSeconds(90));
            System.out.println("  forced retry on " + lastId + ": " + (forced.isDone() ? (forced.isCompletedExceptionally()
                    ? "failed" : forced.get().toString()) : "still waiting") + "; invocations seen: "
                    + data.readAllIssued(Template.of(AssetInvocation.class).where("invocationId", eq(Parliamentarian.invocationIdOf(lastId))), 16)
                    .stream().map(i -> i.issuer().toString()).toList() + "; results: "
                    + data.readAllIssued(Template.of(AssetInvocationResult.class).where("invocationId", eq(Parliamentarian.invocationIdOf(lastId))), 16)
                    .stream().map(i -> i.issuer().peer().value().substring(0, 8) + ":" + i.entry().ok()).toList());
            assertThat(lastArchived).as(lastId + " was archived under a forced retry\n" + String.join("\n", archive.lines.subList(
                    Math.max(0, archive.lines.size() - 12), archive.lines.size()))).isPresent();
            watching.get().close();
            AssetInvocationResult retried = forced.get(60, TimeUnit.SECONDS);
            assertThat(retried.ok()).as(retried.toString()).isTrue();
            ArchiveReceipt lastReceipt = first(minutes, ArchiveReceipt.class, lastId).orElseThrow();
            assertThat(retried.result().get("seq")).as("the retry answered the same record").isEqualTo(lastReceipt.hansardSeq());
            assertThat(data.readAllIssued(Template.of(AssetInvocationResult.class)
                    .where("invocationId", eq(Parliamentarian.invocationIdOf(lastId))), 16))
                    .as("one result per invocation id").hasSize(1);
            System.out.println("  second half minuted; the forced retry on " + lastId + " answered Hansard #" + lastReceipt.hansardSeq());

            // Exactly once, from every surviving view: one minute per motion, one committed claim per
            // verdict at each Java seat, and one Hansard row per decision.
            StringBuilder claims = new StringBuilder();
            for (Map.Entry<String, Clerks.Seat> seat : fleet.seats().entrySet()) {
                claims.append("\n  ").append(seat.getKey()).append(" committed, in log order:");
                for (TakeClaim claim : seat.getValue().committed()) {
                    claims.append("\n    ").append(claim.entryId().value().substring(0, 10)).append(" ")
                            .append(claim.holder()).append("@").append(claim.epoch());
                }
            }
            for (String peer : List.of(CouncilFleet.SPEAKER, CouncilFleet.FLOOR)) {
                Space view = fleet.group(peer).space(Council.MINUTES);
                for (Motion motion : slate) {
                    assertThat(all(view, Minute.class, motion.motionId())).as(peer + " sees one minute of " + motion.motionId()
                            + "; gavel lines: " + all(fleet.space(Council.FLOOR), FloorSpeech.class, motion.motionId()).stream()
                            .filter(sp -> sp.senator().equals("The Speaker")).map(FloorSpeech::text).toList() + claims).hasSize(1);
                    assertThat(all(view, ArchiveReceipt.class, motion.motionId())).as(peer + " sees one receipt of " + motion.motionId()).hasSize(1);
                }
            }
            Set<String> clerksSeen = new HashSet<>();
            for (Motion motion : slate) {
                clerksSeen.add(first(minutes, Minute.class, motion.motionId()).orElseThrow().clerk());
            }
            assertThat(clerksSeen).as("whichever clerk took it").isNotEmpty();
            // Both Java clerks race for every verdict, so each log carries both claims; the log's order
            // decides, and every surviving voter decides the same: the first committed claim per verdict
            // is the same holder and epoch at both seats, and each seat saw all ten verdicts.
            Map<String, Map<String, String>> firstClaims = new LinkedHashMap<>();
            for (Map.Entry<String, Clerks.Seat> seat : fleet.seats().entrySet()) {
                Map<String, String> first = new LinkedHashMap<>();
                for (TakeClaim claim : seat.getValue().committed()) {
                    first.putIfAbsent(claim.entryId().value(), claim.holder().toString() + "@" + claim.epoch());
                }
                firstClaims.put(seat.getKey(), first);
            }
            // A claim submitted in the instant before the leader dies can reach a seat by the leader's
            // rumor while its command never commits (the gap the README describes), so one verdict
            // may lack a committed entry at a seat; the exactly-once checks above still hold for it.
            assertThat(firstClaims.get(CouncilFleet.SPEAKER).size()).as("the Speaker's seat committed a claim for every verdict,"
                    + " one at most lost with the leader: " + firstClaims.get(CouncilFleet.SPEAKER))
                    .isGreaterThanOrEqualTo(slate.size() - 1);
            for (Map.Entry<String, String> entry : firstClaims.get(CouncilFleet.FLOOR).entrySet()) {
                assertThat(firstClaims.get(CouncilFleet.SPEAKER)).as("the two seats decided the same take for " + entry.getKey())
                        .containsEntry(entry.getKey(), entry.getValue());
            }
            assertThat(firstClaims.get(CouncilFleet.FLOOR).size()).as("the Floor's seat saw the verdicts since it sat")
                    .isGreaterThanOrEqualTo(killed.startsWith("the Floor") ? slate.size() / 2 : slate.size());
            archive.send("stop");
            JsonNode done = json(archive.await(line -> line.contains("\"event\":\"done\""), Duration.ofSeconds(60)));
            assertThat(done.path("durable").asInt()).as("the Hansard's body ran once per decision: " + done).isEqualTo(slate.size());
            assertThat(done.path("recorded").asInt()).as("one Hansard row per decision: " + done).isEqualTo(slate.size());

            // The Citizen voted from the browser on every motion, each ballot its own counted voter.
            browsers.send("resident");
            JsonNode citizen = json(browsers.await(line -> line.contains("\"event\":\"resident-state\""), Duration.ofSeconds(30)));
            assertThat(citizen.path("votes").size()).as(citizen.toString()).isEqualTo(slate.size());
            Space votes = fleet.space(Council.VOTES);
            long citizenBallots = votes.readAllIssued(Template.of(VoteCapability.Ballot.class), 10_000).stream()
                    .filter(issued -> issued.issuer().peer().equals(keys.citizen().peerId())).count();
            assertThat(citizenBallots).as("the Citizen's signed ballots").isEqualTo(slate.size());
            Map<String, Integer> votersPerMotion = new LinkedHashMap<>();
            for (Motion motion : slate) {
                votersPerMotion.put(motion.motionId(), (int) votes.readAllIssued(Template.of(VoteCapability.Ballot.class)
                        .where("proposalId", eq(Council.PREFIX + motion.motionId())), 10_000).stream()
                        .map(issued -> issued.issuer().encoded()).distinct().count());
            }
            assertThat(votersPerMotion.values()).as("every voter cast a ballot on every motion: " + votersPerMotion)
                    .allMatch(count -> count == Council.QUORUM);

            // The personas spoke through the fleet model: the fixture on the Speaker's peer answered every prompt.
            ChatModel model = fleet.peer(CouncilFleet.SPEAKER).getBean(ChatModel.class);
            assertThat(model).isInstanceOf(Personas.Fixture.class);
            assertThat(((Personas.Fixture) model).calls()).as("five personas on ten motions")
                    .isEqualTo((long) Personas.PERSONAS.size() * slate.size());
            for (Motion motion : slate) {
                List<FloorSpeech> speeches = all(fleet.space(Council.FLOOR), FloorSpeech.class, motion.motionId());
                assertThat(speeches.stream().map(FloorSpeech::senator).distinct().count())
                        .as("every senator and the Speaker spoke on " + motion.motionId())
                        .isGreaterThanOrEqualTo(Senators.SCRIPTED.size() + Personas.PERSONAS.size() + 2);
            }

            // The gallery's scoreboard carries every decision, minute, and Hansard sequence.
            browsers.send("board");
            JsonNode board = json(browsers.await(line -> line.contains("\"event\":\"board\""), Duration.ofSeconds(30)));
            assertThat(board.path("rows").size()).as(board.toString()).isEqualTo(slate.size());
            for (JsonNode row : board.path("rows")) {
                assertThat(row.path("winner").asText()).as(row.toString()).isIn(Council.AYE, Council.NAY);
                assertThat(row.path("minutedBy").isNull()).as(row.toString()).isFalse();
                assertThat(row.path("hansardSeq").asText()).as(row.toString()).isNotBlank();
            }
            assertThat(board.path("status").path("scheme").asText()).isEqualTo("wss");
            browsers.send("stop");
            assertThat(browsers.process.waitFor(30, TimeUnit.SECONDS)).as("the browsers closed").isTrue();
            assertThat(browsers.count(line -> line.contains("\"event\":\"pageerror\""))).as(String.join("\n", browsers.lines)).isZero();
            System.out.println("  session complete in " + ms(tSession) + " ms; whole test " + ms(t0) + " ms");
        }
    }

    /** Puts one motion and waits for its minute and its archive receipt. */
    private static void sit(Fleet fleet, Space minutes, Motion motion) throws InterruptedException {
        long t = System.nanoTime();
        fleet.table(motion);
        Optional<Minute> minute = await(() -> first(minutes, Minute.class, motion.motionId()), Duration.ofSeconds(120));
        assertThat(minute).as(motion.motionId() + " was minuted; floor so far: "
                + all(fleet.space(Council.FLOOR), FloorSpeech.class, motion.motionId())).isPresent();
        Optional<ArchiveReceipt> receipt = await(() -> first(minutes, ArchiveReceipt.class, motion.motionId()), Duration.ofSeconds(90));
        assertThat(receipt).as(motion.motionId() + " was archived").isPresent();
        assertThat(receipt.get().hansardSeq()).isNotBlank();
        System.out.println("  " + motion.motionId() + " " + minute.get().winner() + " (" + minute.get().tally() + ") by "
                + minute.get().clerk() + ", Hansard #" + receipt.get().hansardSeq() + ", precedent: " + receipt.get().precedent()
                + " [" + ms(t) + " ms]");
    }

    private static long relayed(Map<PeerId, PeerNode.RelayStats> stats, PeerId target) {
        PeerNode.RelayStats found = stats.get(target);
        return found == null ? 0 : found.framesForwarded();
    }

    private static long ms(long since) {
        return (System.nanoTime() - since) / 1_000_000;
    }
}
