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

import ai.badmonkey.agentspaces.agent.annotation.AgentSpec;
import ai.badmonkey.agentspaces.agent.annotation.Ballot;
import ai.badmonkey.agentspaces.agent.annotation.OnDecision;
import ai.badmonkey.agentspaces.agent.annotation.Propose;
import ai.badmonkey.agentspaces.agent.annotation.SpaceRef;
import ai.badmonkey.agentspaces.api.space.Space;
import ai.badmonkey.agentspaces.api.space.Template;
import ai.badmonkey.agentspaces.capabilities.vote.VoteCapability;
import ai.badmonkey.agentspaces.examples.jev.Support.Escalation;
import ai.badmonkey.agentspaces.examples.jev.Support.EscalationDecision;
import org.springaicommunity.typesafe.TypeSafeClient;
import org.springaicommunity.typesafe.question.Noul;

import java.time.Duration;
import java.util.Map;
import java.util.Objects;

import static ai.badmonkey.agentspaces.api.space.Matchers.eq;

/**
 * The council that decides whether a very angry customer gets a person. The lead's
 * {@code @Propose} turns each {@link Escalation} cue into a vote with a fixed shape (two
 * options, a quorum of three); three councillors on three judge peers each ask Jev one
 * {@code Noul} of their own concern over the customer's message and cast a signed ballot;
 * the lead's {@code @OnDecision} records the outcome once the third ballot closes the vote.
 * Three peers, three concerns, three signatures: the space holds the reasoning.
 */
public final class Council {

    /** The proposal id prefix the three annotations share. */
    public static final String PREFIX = "human:";

    /** One councillor's concern: the question it puts to Jev, and its name for the ledger. */
    public enum Concern {
        RETENTION("retention", "Is the customer threatening to leave, cancel, or dispute a charge?"),
        PERSON("asks_for_person", "Is the customer asking for a person, or complaining that nobody has answered?"),
        RISK("risk", "Does the message mention legal action, a bank dispute, or harm?");

        final String question;
        final String text;

        Concern(String question, String text) {
            this.question = question;
            this.text = text;
        }
    }

    private Council() {
    }

    /** The lead: opens one vote per escalation and records the decision. */
    @AgentSpec(name = "council-lead", description = "Puts very angry customers to the council and records its decision",
            goals = {"open votes", "record decisions"})
    public static final class Lead {

        @Propose(space = Support.VERDICTS, vote = Support.COUNCIL, prefix = PREFIX, key = "ticketId",
                options = {"human", "bot"}, quorum = 3, lease = "12h", subscriptionLease = "12h")
        public String open(Escalation escalation) {
            return "Customer " + escalation.customer() + " scored " + escalation.frustration()
                    + " on the frustration rubric. Should a person take over ticket " + escalation.ticketId() + "?";
        }

        @OnDecision(space = Support.COUNCIL, prefix = PREFIX, resultSpace = Support.VERDICTS, resultLease = "24h")
        public EscalationDecision record(VoteCapability.Decision decision) {
            return new EscalationDecision(decision.proposalId().substring(PREFIX.length()), decision.winner(),
                    decision.tally().toString());
        }
    }

    /** A councillor: one concern, one Jev question, one signed ballot per proposal. */
    @AgentSpec(name = "councillor", description = "Votes human or bot from one typed question over the customer's message",
            goals = {"vote on escalations"})
    public static final class Councillor {

        @SpaceRef(Support.VERDICTS)
        Space verdicts;

        private final Concern concern;
        private final TypeSafeClient jev;

        public Councillor(Concern concern, TypeSafeClient jev) {
            this.concern = Objects.requireNonNull(concern, "concern");
            this.jev = Objects.requireNonNull(jev, "jev");
        }

        @Ballot(space = Support.COUNCIL, prefix = PREFIX, lease = "12h")
        public String vote(VoteCapability.Proposal proposal) {
            String ticketId = proposal.proposalId().substring(PREFIX.length());
            Escalation escalation = verdicts.read(Template.of(Escalation.class).where("ticketId", eq(ticketId)),
                    Duration.ofSeconds(10)).orElse(null);
            if (escalation == null) {
                return null;                               // nothing on the record: abstain
            }
            double truth = jev.systemOne(escalation.message(), Map.of(concern.question, Noul.of(concern.text)))
                    .noulValue(concern.question);
            return truth >= 0.5 ? "human" : "bot";
        }
    }
}
