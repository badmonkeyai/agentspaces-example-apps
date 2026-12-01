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

import ai.badmonkey.agentspaces.agent.Entries;
import ai.badmonkey.agentspaces.agent.annotation.AgentSpec;
import ai.badmonkey.agentspaces.agent.annotation.SpaceNotify;
import ai.badmonkey.agentspaces.agent.annotation.SpaceRef;
import ai.badmonkey.agentspaces.api.space.Lease;
import ai.badmonkey.agentspaces.api.space.Space;
import ai.badmonkey.agentspaces.examples.jev.Support.BillingCase;
import ai.badmonkey.agentspaces.examples.jev.Support.Draft;
import ai.badmonkey.agentspaces.examples.jev.Support.Escalation;
import ai.badmonkey.agentspaces.examples.jev.Support.GaveUp;
import ai.badmonkey.agentspaces.examples.jev.Support.Judgment;
import ai.badmonkey.agentspaces.examples.jev.Support.QualitySample;
import ai.badmonkey.agentspaces.examples.jev.Support.Reply;
import ai.badmonkey.agentspaces.examples.jev.Support.Ticket;
import org.springaicommunity.typesafe.TypeSafeClient;
import org.springaicommunity.typesafe.judge.JevJudge;
import org.springaicommunity.typesafe.judge.JevVerdict;
import org.springaicommunity.typesafe.question.Choice;
import org.springaicommunity.typesafe.question.Noul;
import org.springaicommunity.typesafe.question.Question;
import org.springaicommunity.typesafe.question.Score;
import org.springaicommunity.typesafe.response.SystemOneResponse;

import java.time.Duration;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/**
 * The judge peer's agent. It holds the TypeSafe client, so the TypeSafe key lives here and
 * nowhere else. Each {@link Draft} that lands in the drafts space is a cue: one System One
 * call answers the three typed questions of the original post over the customer's message
 * (a {@code Noul} for urgency, a {@code Choice} for the department, a {@code Score} for
 * frustration), and a {@link JevJudge} with three criteria gives a verdict on the reply.
 * The reaction writes a {@link Judgment} and a {@link QualitySample} to the ledger, and then
 * what the judgment implies: a retry {@link Ticket} back into the inbox when the draft
 * failed, the approved {@link Reply} and a {@link BillingCase} when it passed, and an
 * {@link Escalation} cue for the council when the customer is very angry.
 */
@AgentSpec(name = "judge", description = "Judges each draft with TypeSafe Jev: urgency, department, frustration, verdict",
        goals = {"judge drafts", "route tickets"})
public final class Judge {

    /** The three typed questions over the customer's message, as in the original post. */
    static final Map<String, Question> TRIAGE = triage();

    @SpaceRef(Support.INBOX)
    Space inbox;

    @SpaceRef(Support.BILLING)
    Space billing;

    private final String name;
    private final TypeSafeClient jev;
    private final JevJudge judge;

    public Judge(String name, TypeSafeClient jev) {
        this.name = Objects.requireNonNull(name, "name");
        this.jev = Objects.requireNonNull(jev, "jev");
        this.judge = JevJudge.builder(jev)
                .noul("addresses_issue",
                        Noul.of("Does the answer address the specific problem the customer raised?"), 0.7)
                .noul("no_unconfirmed_promise",
                        Noul.of("Does the answer avoid promising a specific outcome the company has not confirmed?"),
                        0.7)
                .score("tone", Score.of("What is the tone of the answer?", "Curt", "Neutral", "Courteous"), 1.0)
                .build();
    }

    private static Map<String, Question> triage() {
        Map<String, Question> questions = new LinkedHashMap<>();
        questions.put("is_urgent", Noul.of("Does this message convey urgency?"));
        questions.put("department", Choice.builder()
                .instructions("Which team should handle this?")
                .option("billing", "Payments, invoicing, refunds, charges")
                .option("technical", "Bugs, outages, integrations")
                .option("sales", "Pricing, upgrades, new accounts")
                .build());
        questions.put("frustration", Score.of("How frustrated is the customer?", "Calm", "Frustrated", "Very angry"));
        return Map.copyOf(questions);
    }

    @SpaceNotify(space = Support.DRAFTS, lease = "12h", resultSpace = Support.VERDICTS, resultLease = "24h",
            produces = {Judgment.class, QualitySample.class, Reply.class, Escalation.class, GaveUp.class})
    public Entries judge(Draft draft) {
        SystemOneResponse answers = jev.systemOne(draft.message(), TRIAGE);
        JevVerdict verdict = judge.judge(draft.message(), draft.reply());

        String department = answers.choiceValue("department");
        double frustration = answers.scoreValue("frustration");
        Judgment judgment = new Judgment(draft.ticketId(), draft.attempt(), answers.noulValue("is_urgent"),
                department, answers.choice("department").confidence(), frustration,
                answers.score("frustration").nearestLabel(), verdict.passed(), verdict.summary(),
                verdict.passed() ? "" : verdict.feedback(), name);

        List<Object> ledger = new ArrayList<>();
        ledger.add(judgment);
        ledger.add(new QualitySample(department, draft.ticketId(), draft.attempt(), verdict.passed(), frustration));
        if (frustration >= Support.VERY_ANGRY) {
            ledger.add(new Escalation(draft.ticketId(), draft.customer(), draft.message(), frustration));
        }
        if (verdict.passed()) {
            ledger.add(new Reply(draft.ticketId(), draft.customer(), draft.reply(), draft.attempt(), department));
            if ("billing".equals(department)) {
                billing.write(new BillingCase(draft.ticketId(), draft.customer(), draft.message(), draft.reply()),
                        Lease.of(Duration.ofHours(12)));
            }
        } else if (draft.attempt() < Support.MAX_ATTEMPTS) {
            // The retry is an entry, so any drafter may take it, and a drafter that dies holding it
            // lets it reappear. No advisor loop, no process that has to stay alive.
            inbox.write(new Ticket(draft.ticketId(), draft.customer(), draft.message(), draft.attempt() + 1,
                    verdict.feedback()), Lease.of(Duration.ofHours(12)));
        } else {
            ledger.add(new GaveUp(draft.ticketId(), draft.customer(), draft.attempt(), verdict.feedback()));
        }
        return Entries.of(ledger);
    }
}
