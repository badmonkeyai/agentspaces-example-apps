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
package ai.badmonkey.agentspaces.opscenter.agents;

import ai.badmonkey.agentspaces.agent.annotation.AgentSpec;
import ai.badmonkey.agentspaces.agent.annotation.Ballot;
import ai.badmonkey.agentspaces.agent.annotation.OnDecision;
import ai.badmonkey.agentspaces.agent.annotation.Propose;
import ai.badmonkey.agentspaces.agent.annotation.SpaceNotify;
import ai.badmonkey.agentspaces.agent.annotation.SpaceRef;
import ai.badmonkey.agentspaces.api.space.Lease;
import ai.badmonkey.agentspaces.api.space.Space;
import ai.badmonkey.agentspaces.api.space.Template;
import ai.badmonkey.agentspaces.capabilities.vote.VoteCapability;
import ai.badmonkey.agentspaces.opscenter.domain.Incidents.RemediationDecision;
import ai.badmonkey.agentspaces.opscenter.domain.Incidents.RemediationProposal;
import ai.badmonkey.agentspaces.opscenter.domain.Incidents.RiskReview;
import ai.badmonkey.agentspaces.opscenter.fleet.OpsFleet;
import org.springframework.ai.chat.client.ChatClient;

import java.time.Duration;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.TreeMap;
import java.util.stream.Collectors;

import static ai.badmonkey.agentspaces.api.space.Matchers.eq;

/**
 * The risk panel: a reliability quorum over every remediation proposal. The lead opens a
 * vote when a proposal appears and records the decision once the tally reaches quorum.
 * Three judges, each on its own peer with its own model and its own concern, cast one
 * signed ballot each. The dissent stays on the record, and anyone can recount the tally
 * from the signed ballots in the reviews space.
 */
public final class RiskPanel {

    /** Proposal ids on the reviews space start with this, so the panel ignores other votes. */
    public static final String PREFIX = "remediation:";
    public static final String APPROVE = "approve";
    public static final String REJECT = "reject";
    public static final List<String> OPTIONS = List.of(APPROVE, REJECT);
    public static final int QUORUM = 3;

    private RiskPanel() {
    }

    public static String voteId(String incidentId) {
        return PREFIX + incidentId;
    }

    public static String incidentOf(String voteId) {
        return voteId.startsWith(PREFIX) ? voteId.substring(PREFIX.length()) : voteId;
    }

    /**
     * Why an operator approval of this incident must be refused, or empty when the panel passed it.
     * The human gate sits behind the panel: a person approves what the quorum approved and nothing
     * else, so a remediation the panel rejected never reaches the executors on a human's say. The
     * console command and the dispatcher both ask this, because an approval entry can also arrive
     * from a peer that is not the console. A decision that has not reached this replica yet is
     * waited for up to {@code wait}; a decision that is not there by then counts as no decision.
     */
    public static Optional<String> refusal(Space evidence, String incidentId, Duration wait) {
        long deadline = System.nanoTime() + wait.toNanos();
        Optional<RemediationDecision> decision = decisionOn(evidence, incidentId);
        while (decision.isEmpty() && System.nanoTime() < deadline) {
            try {
                Thread.sleep(100);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                break;
            }
            decision = decisionOn(evidence, incidentId);
        }
        if (decision.isEmpty()) {
            return Optional.of("the risk panel has not decided on " + incidentId + " yet");
        }
        RemediationDecision decided = decision.get();
        return APPROVE.equals(decided.outcome()) ? Optional.empty()
                : Optional.of("the risk panel rejected " + incidentId + " (" + decided.tally() + ")");
    }

    private static Optional<RemediationDecision> decisionOn(Space evidence, String incidentId) {
        return evidence.readAll(Template.of(RemediationDecision.class).where("incidentId", eq(incidentId)), 1)
                .stream().findFirst();
    }

    /** Opens the vote for each proposal and writes the decision when it closes. */
    @AgentSpec(name = "risk-lead", description = "Puts each remediation proposal to the risk panel and records the decision",
            goals = {"decide remediations"})
    public static final class Lead {

        /**
         * One vote per remediation, as one annotation (ISSUE-Propose): the shape
         * is fixed and the cue decides only the question. The binder opens once
         * per incident, as this agent, and a redelivered proposal opens nothing.
         */
        @Propose(space = OpsFleet.EVIDENCE, vote = OpsFleet.REVIEWS, prefix = PREFIX, key = "incidentId",
                options = {"approve", "reject"}, quorum = QUORUM, lease = "12h", subscriptionLease = "12h",
                description = "Opens a risk-panel vote on a remediation proposal, one vote per incident")
        public String open(RemediationProposal proposal) {
            return "Approve remediation for " + proposal.incidentId() + ": " + proposal.action()
                    + ". Reversible: " + (proposal.reversible() ? "yes" : "no")
                    + ". Rationale: " + proposal.rationale();
        }

        @OnDecision(space = OpsFleet.REVIEWS, prefix = PREFIX, lease = "12h",
                resultSpace = OpsFleet.EVIDENCE, resultLease = "12h")
        public RemediationDecision record(VoteCapability.Decision decision) {
            String incidentId = incidentOf(decision.proposalId());
            String tally = new TreeMap<>(decision.tally()).entrySet().stream()
                    .map(e -> e.getKey() + "=" + e.getValue())
                    .collect(Collectors.joining(", "));
            return new RemediationDecision(incidentId, Remediation.proposalId(incidentId), decision.winner(), tally,
                    decision.granularity().name());
        }
    }

    /** One seat on the panel. The proposal is the cue; the ballot is the answer. */
    @AgentSpec(name = "risk-judge", description = "Reviews a remediation proposal from one concern and casts a ballot",
            goals = {"review risk"})
    public static final class Judge {

        private static final String SYSTEM = """
                You sit on an operations center's risk panel. Review the proposed remediation from your
                concern, choose exactly one of the offered options, and give a one-sentence reason.
                Answer in the requested JSON only.""";

        @SpaceRef(OpsFleet.EVIDENCE)
        Space evidence;

        private final String seat;
        private final String concern;
        private final ChatClient chat;

        public Judge(String seat, String concern, ChatClient chat) {
            this.seat = seat;
            this.concern = concern;
            this.chat = chat;
        }

        @Ballot(space = OpsFleet.REVIEWS, prefix = PREFIX, lease = "12h")
        public String judge(VoteCapability.Proposal proposal) {
            Verdict verdict = chat.prompt()
                    .system(SYSTEM)
                    .user("Your concern: " + concern + "\nProposal: " + proposal.question()
                            + "\nOptions: " + String.join(", ", proposal.options()))
                    .call()
                    .entity(Verdict.class);
            if (verdict == null || !proposal.options().contains(verdict.option())) {
                return null;    // abstain rather than cast an option the proposal does not offer
            }
            String incidentId = incidentOf(proposal.proposalId());
            evidence.write(new RiskReview(incidentId, Remediation.proposalId(incidentId), seat, verdict.option(),
                    verdict.reason()), Lease.of(Duration.ofHours(12)));
            return verdict.option();
        }

        public record Verdict(String option, String reason) {
        }
    }
}
