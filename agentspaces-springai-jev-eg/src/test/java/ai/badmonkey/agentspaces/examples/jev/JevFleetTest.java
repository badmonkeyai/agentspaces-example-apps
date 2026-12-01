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
package ai.badmonkey.agentspaces.examples.jev;

import ai.badmonkey.agentspaces.api.space.Space;
import ai.badmonkey.agentspaces.examples.jev.Support.BillingReceipt;
import ai.badmonkey.agentspaces.examples.jev.Support.DepartmentQuality;
import ai.badmonkey.agentspaces.examples.jev.Support.Draft;
import ai.badmonkey.agentspaces.examples.jev.Support.EscalationDecision;
import ai.badmonkey.agentspaces.examples.jev.Support.Judgment;
import ai.badmonkey.agentspaces.examples.jev.Support.Reply;
import ai.badmonkey.agentspaces.examples.jev.Support.Ticket;
import ai.badmonkey.agentspaces.springai.model.ModelServer;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Path;
import java.time.Duration;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * The whole flow over loopback TCP with the fixture model and the fixture Jev: nine peers,
 * three customer messages, no keys, wall clock throughout. The numbers it prints at the end
 * are the ones the README and the blog draft quote.
 */
class JevFleetTest {

    @TempDir
    Path keystore;

    /** Holds the first drafter that takes a ticket until the test kills it. */
    static final class CrashSwitch implements Drafter.Hook {
        private final CountDownLatch armed = new CountDownLatch(1);
        private volatile boolean killed;
        private volatile String victim;

        @Override
        public void beforeDrafting(String worker, Ticket ticket) {
            synchronized (this) {
                if (victim != null) {
                    return;
                }
                victim = worker;
            }
            armed.countDown();
            long deadline = System.nanoTime() + Duration.ofSeconds(60).toNanos();
            while (!killed && System.nanoTime() < deadline) {
                try {
                    Thread.sleep(50);
                } catch (InterruptedException e) {
                    // The binder interrupts its worker when the peer closes: that is the death.
                    Thread.currentThread().interrupt();
                    killed = true;
                }
            }
            if (killed) {
                throw new IllegalStateException(worker + " died mid-draft");
            }
        }

        boolean awaitTake(Duration timeout) throws InterruptedException {
            return armed.await(timeout.toMillis(), TimeUnit.MILLISECONDS);
        }

        String victim() {
            return victim;
        }

        void kill() {
            killed = true;
        }
    }

    @Test
    @Timeout(420)
    void typedJudgmentRunsAcrossTheFleetWithRetriesExactlyOnceBillingAndACouncil() throws Exception {
        CrashSwitch crash = new CrashSwitch();
        long t0 = System.nanoTime();
        try (JevFleet.Fleet fleet = JevFleet.Fleet.start(JevFleet.freePorts(JevFleet.PEERS.size()),
                keystore.resolve("model-server"), JevFleet.freePorts(1)[0], false, false, crash)) {
            long startedMillis = (System.nanoTime() - t0) / 1_000_000;
            Thread.sleep(3000);
            Space verdicts = fleet.space(Support.VERDICTS);
            Space drafts = fleet.space(Support.DRAFTS);

            // Act one: a double charge. The first drafter to take it dies holding it; the ticket
            // reappears when its lease lapses and the other drafter writes the draft.
            fleet.submit("T-1", "Dana", "My card was charged twice for the same order and I want the duplicate refunded.");
            assertThat(crash.awaitTake(Duration.ofSeconds(60))).as("a drafter took T-1").isTrue();
            String victim = crash.victim();
            String survivor = victim.equals("drafter-a") ? "drafter-b" : "drafter-a";
            crash.kill();
            fleet.kill(victim);

            Draft firstDraft = JevFleet.await(() -> JevFleet.first(drafts, Draft.class, "T-1"), Duration.ofSeconds(120))
                    .orElseThrow();
            assertThat(firstDraft.draftedBy()).as("the surviving drafter finished the job").isEqualTo(survivor);
            assertThat(firstDraft.attempt()).isEqualTo(1);

            // Jev fails the generic first draft; the retry is a ticket, taken again, judged again.
            Judgment first = JevFleet.await(() -> JevFleet.all(verdicts, Judgment.class, "T-1").stream()
                    .filter(j -> j.attempt() == 1).findFirst(), Duration.ofSeconds(60)).orElseThrow();
            assertThat(first.passed()).isFalse();
            assertThat(first.summary()).contains("addresses_issue=FAILED");
            assertThat(first.department()).isEqualTo("billing");
            assertThat(first.frustrationLabel()).isEqualTo("Frustrated");
            assertThat(first.feedback()).isNotBlank();

            Judgment second = JevFleet.await(() -> JevFleet.all(verdicts, Judgment.class, "T-1").stream()
                    .filter(j -> j.attempt() == 2).findFirst(), Duration.ofSeconds(120)).orElseThrow();
            assertThat(second.passed()).isTrue();
            Reply reply = JevFleet.await(() -> JevFleet.first(verdicts, Reply.class, "T-1"), Duration.ofSeconds(30))
                    .orElseThrow();
            assertThat(reply.attempt()).isEqualTo(2);
            assertThat(reply.reply().toLowerCase(Locale.ROOT)).contains("refund");
            List<Draft> t1Drafts = JevFleet.await(() -> {
                List<Draft> found = JevFleet.all(drafts, Draft.class, "T-1");
                return found.size() >= 2 ? Optional.of(found) : Optional.<List<Draft>>empty();
            }, Duration.ofSeconds(30)).orElseThrow();
            assertThat(t1Drafts).extracting(Draft::attempt).containsExactlyInAnyOrder(1, 2);

            // Billing takes the case exactly once through the ordered log.
            BillingReceipt receipt = JevFleet.await(() -> JevFleet.first(verdicts, BillingReceipt.class, "T-1"),
                    Duration.ofSeconds(120)).orElseThrow();
            assertThat(receipt.handledBy()).isIn("billing-a", "billing-b");

            // Act two: a technical ticket, judged once, passed, routed to technical, no billing case.
            long t2 = System.nanoTime();
            fleet.submit("T-2", "Luis", "The webhook integration stopped firing after your update last night; our orders are stuck.");
            Reply technical = JevFleet.await(() -> JevFleet.first(verdicts, Reply.class, "T-2"), Duration.ofSeconds(120))
                    .orElseThrow();
            long t2Millis = (System.nanoTime() - t2) / 1_000_000;
            assertThat(technical.department()).isEqualTo("technical");
            assertThat(technical.attempt()).isEqualTo(1);

            // Act three: a very angry customer. Jev scores the message, the lead opens the vote, three
            // councillors each ask one question and sign one ballot, the decision is a person.
            fleet.submit("T-3", "Priya", "This is the third time I have written and nobody answers. Cancel everything, I am disputing the charge with my bank.");
            EscalationDecision decision = JevFleet.await(() -> JevFleet.first(verdicts, EscalationDecision.class, "T-3"),
                    Duration.ofSeconds(120)).orElseThrow();
            assertThat(decision.decision()).isEqualTo("human");
            assertThat(decision.tally()).contains("human=3");
            Judgment angry = JevFleet.first(verdicts, Judgment.class, "T-3").orElseThrow();
            assertThat(angry.frustrationLabel()).isEqualTo("Very angry");
            JevFleet.await(() -> JevFleet.first(verdicts, BillingReceipt.class, "T-3"), Duration.ofSeconds(120))
                    .orElseThrow();

            // The running score per department: three billing judgments (two for T-1, one for T-3),
            // two passed; one technical judgment, passed.
            DepartmentQuality billing = JevFleet.await(() -> JevFleet.quality(verdicts, "billing")
                    .filter(q -> q.judged() >= 3), Duration.ofSeconds(60)).orElseThrow();
            assertThat(billing.judged()).isEqualTo(3);
            assertThat(billing.passed()).isEqualTo(2);
            DepartmentQuality technicalQuality = JevFleet.await(() -> JevFleet.quality(verdicts, "technical"),
                    Duration.ofSeconds(60)).orElseThrow();
            assertThat(technicalQuality.judged()).isEqualTo(1);
            assertThat(technicalQuality.passed()).isEqualTo(1);

            Thread.sleep(3000);     // let any duplicate surface before counting
            assertThat(JevFleet.all(verdicts, BillingReceipt.class, "T-1")).as("exactly one receipt for T-1").hasSize(1);
            assertThat(JevFleet.all(verdicts, BillingReceipt.class, "T-3")).as("exactly one receipt for T-3").hasSize(1);
            assertThat(JevFleet.all(verdicts, Judgment.class, "T-2")).hasSize(1);
            assertThat(JevFleet.all(verdicts, EscalationDecision.class, "T-3")).hasSize(1);

            // The ledger: every record signed by the agent that wrote it, on the peer that holds the key.
            List<String> ledger = fleet.ledger().lines();
            assertThat(ledger).allSatisfy(line -> assertThat(line).contains(" · by "));
            assertThat(ledger).anySatisfy(line -> assertThat(line).startsWith("judgment  T-1 attempt 1").contains("FAILED")
                    .contains("by judge@"));
            assertThat(ledger).anySatisfy(line -> assertThat(line).startsWith("council   T-3: human"));
            assertThat(ledger).anySatisfy(line -> assertThat(line).startsWith("receipt   T-1").contains("by billing-clerk@"));

            // The credentials: only the model-server holds a key for Haiku, only the judges for Jev.
            assertThat(fleet.peer("model-server").getBean(FixtureHaiku.class)).isNotNull();
            assertThat(fleet.peer(survivor).getBeanProvider(FixtureHaiku.class).getIfAvailable()).isNull();
            assertThat(fleet.peer(survivor).getBeanProvider(FixtureJev.class).getIfAvailable()).isNull();
            assertThat(fleet.peer("judge-lead").getBean(FixtureJev.class)).isNotNull();

            long served = fleet.peer("model-server").getBean(ModelServer.class).served();
            long haikuCalls = fleet.peer("model-server").getBean(FixtureHaiku.class).calls();
            long jevCalls = 0;
            for (String judge : List.of("judge-lead", "judge-b", "judge-c")) {
                jevCalls += fleet.peer(judge).getBean(FixtureJev.class).calls();
            }
            long totalMillis = (System.nanoTime() - t0) / 1_000_000;
            System.out.printf(Locale.ROOT, "%nmeasured on the fixture path:%n"
                    + "  fleet of %d peers started in %d ms%n"
                    + "  T-2 (one draft, one judgment) from inbox to approved reply: %d ms%n"
                    + "  model requests served by the model-server: %d (fixture Haiku calls %d)%n"
                    + "  System One requests across the three judge peers: %d%n"
                    + "  whole scenario, including the 20 s lease lapse of the killed drafter: %d ms%n"
                    + "  ledger lines: %d%n%n", JevFleet.PEERS.size(), startedMillis, t2Millis, served, haikuCalls,
                    jevCalls, totalMillis, ledger.size());
            ledger.forEach(line -> System.out.println("  " + line));
        }
    }
}
