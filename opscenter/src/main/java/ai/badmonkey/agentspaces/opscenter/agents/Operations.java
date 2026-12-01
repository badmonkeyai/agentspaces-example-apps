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
import ai.badmonkey.agentspaces.agent.annotation.OrderedTake;
import ai.badmonkey.agentspaces.agent.annotation.SpaceNotify;
import ai.badmonkey.agentspaces.agent.annotation.SpaceRef;
import ai.badmonkey.agentspaces.api.space.Space;
import ai.badmonkey.agentspaces.api.space.Template;
import ai.badmonkey.agentspaces.capabilities.orderedlog.RaftLog;
import ai.badmonkey.agentspaces.opscenter.domain.Incidents.Diagnosis;
import ai.badmonkey.agentspaces.opscenter.domain.Incidents.IncidentRecord;
import ai.badmonkey.agentspaces.opscenter.domain.Incidents.OperatorApproval;
import ai.badmonkey.agentspaces.opscenter.domain.Incidents.RemediationDecision;
import ai.badmonkey.agentspaces.opscenter.domain.Incidents.RemediationOrder;
import ai.badmonkey.agentspaces.opscenter.domain.Incidents.RemediationProposal;
import ai.badmonkey.agentspaces.opscenter.domain.Incidents.RemediationReceipt;
import ai.badmonkey.agentspaces.opscenter.domain.Incidents.RiskReview;
import ai.badmonkey.agentspaces.opscenter.domain.Incidents.Telemetry;
import ai.badmonkey.agentspaces.opscenter.fleet.OpsFleet;

import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.function.Function;
import java.util.logging.Logger;

import static ai.badmonkey.agentspaces.api.space.Matchers.eq;

/**
 * The operations side of the center: the person who approves, the dispatcher that turns
 * an approval into an order, the executors that race for the order through the Raft log,
 * and the recorder that closes the incident with its evidence chain. The risk panel's
 * decision binds the person: an approval counts only for a remediation the panel approved,
 * and a remediation the panel rejected is closed by the recorder as rejected.
 */
public final class Operations {

    private Operations() {
    }

    /**
     * The human in the loop. In a staffed center the approval comes from the console, where
     * a person reads the decision and the dissent and presses Approve; that path dispatches
     * an {@link OperatorApproval} through the console peer's signed identity. Headless, a
     * simulated officer approves what the panel approved after a short review delay, and
     * says so in the note. A rejection gets no approval from either path: the console
     * refuses one, and the recorder closes the incident as rejected.
     */
    @AgentSpec(name = "watch-officer", description = "Approves a remediation the risk panel accepted",
            goals = {"keep human authority"})
    public static final class WatchOfficer {

        private final String operator;
        private final boolean simulated;
        private final Duration reviewTime;

        public WatchOfficer(String operator, boolean simulated, Duration reviewTime) {
            this.operator = operator;
            this.simulated = simulated;
            this.reviewTime = reviewTime;
        }

        @SpaceNotify(space = OpsFleet.EVIDENCE, lease = "12h", resultLease = "12h",
                description = "Approves a remediation the risk panel approved, after a review delay; "
                        + "answers nothing to a rejection, and nothing at all when a person staffs the console")
        public OperatorApproval review(RemediationDecision decision) {
            if (!simulated || !RiskPanel.APPROVE.equals(decision.outcome())) {
                return null;    // a rejection ends here; a staffed center waits for the console
            }
            try {
                Thread.sleep(reviewTime);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                return null;
            }
            return new OperatorApproval(decision.incidentId(), decision.proposalId(), operator,
                    "Simulated officer: approved after reading the tally (" + decision.tally() + ")");
        }
    }

    /**
     * Turns a signed approval into an order on the ordered space, once the risk panel has approved
     * the remediation too. An approval of a remediation the panel rejected, or has not decided,
     * writes no order.
     */
    @AgentSpec(name = "dispatcher", description = "Places an approved remediation on the ordered actions space",
            goals = {"dispatch remediations"})
    public static final class Dispatcher {

        private static final Logger LOG = Logger.getLogger(Dispatcher.class.getName());
        /** How long a decision may lag behind its approval on this peer's replica. */
        private static final Duration DECISION_WAIT = Duration.ofSeconds(5);

        @SpaceRef(OpsFleet.EVIDENCE)
        Space evidence;

        @SpaceNotify(space = OpsFleet.EVIDENCE, lease = "12h", resultSpace = OpsFleet.ACTIONS, resultLease = "12h",
                description = "Places an operator-approved remediation on the ordered actions space as an order; "
                        + "refuses an approval for a remediation the risk panel did not approve")
        public RemediationOrder dispatch(OperatorApproval approval) {
            Optional<String> refusal = RiskPanel.refusal(evidence, approval.incidentId(), DECISION_WAIT);
            if (refusal.isPresent()) {
                LOG.warning("dispatcher refuses the approval of " + approval.incidentId() + ": " + refusal.get());
                return null;    // no order, so no executor ever sees it
            }
            Optional<RemediationProposal> proposal = evidence.readAll(
                    Template.of(RemediationProposal.class).where("incidentId", eq(approval.incidentId())), 1)
                    .stream().findFirst();
            return proposal.map(p -> new RemediationOrder(approval.incidentId(), approval.proposalId(),
                    "order-" + approval.incidentId(), p.action())).orElse(null);
        }
    }

    /**
     * The one step that cannot happen twice. Three executors race for every order and the
     * Raft log commits exactly one claimant. The receipt carries the commit index, so the
     * record shows where in the log the action was committed.
     */
    @AgentSpec(name = "executor", description = "Executes an approved remediation exactly once",
            goals = {"execute remediations"})
    public static final class Executor {

        private final RaftLog raft;
        private final String name;

        public Executor(RaftLog raft, String name) {
            this.raft = raft;
            this.name = name;
        }

        @OrderedTake(space = OpsFleet.ACTIONS, lease = "30s", pollTimeout = "2s",
                resultSpace = OpsFleet.EVIDENCE, resultLease = "12h",
                description = "Executes an order exactly once: the Raft log commits one claimant, and the "
                        + "receipt carries the commit index")
        public RemediationReceipt execute(RemediationOrder order) {
            try {
                Thread.sleep(300);  // the work itself
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            }
            return new RemediationReceipt(order.incidentId(), order.orderId(), order.action(), name,
                    raft.commitIndex());
        }
    }

    /**
     * Closes the incident. The record is assembled from what the space already holds: every
     * entry about the incident, read with its issuer, so each line names who signed it and
     * how strongly. Nothing here is narrated after the fact. Every line reads {@code PEER_ASSERTED}
     * because each peer signs with its own key and vouches for the agents it hosts; an agent
     * with a certified key of its own ({@code PeerIdentity.subordinate}) would read
     * {@code AGENT_ATTESTED} and name itself. An executed remediation closes as
     * {@code remediated}; one the risk panel rejected closes as {@code rejected}, with the
     * evidence gathered up to the decision and no approval or receipt in it.
     */
    @AgentSpec(name = "recorder", description = "Closes an incident with its full evidence chain",
            goals = {"record incidents"})
    public static final class Recorder {

        public static final String REMEDIATED = "remediated";
        public static final String REJECTED = "rejected";
        /** How long the judges' reviews may lag behind the decision on this peer's replica. */
        private static final Duration REVIEW_WAIT = Duration.ofSeconds(3);

        @SpaceRef(OpsFleet.EVIDENCE)
        Space evidence;

        @SpaceNotify(space = OpsFleet.EVIDENCE, lease = "12h", resultLease = "12h",
                description = "Closes an executed incident as remediated, with the evidence chain: "
                        + "every entry about it, each line naming the peer that signed it")
        public IncidentRecord close(RemediationReceipt receipt) {
            return record(receipt.incidentId(), REMEDIATED);
        }

        @SpaceNotify(space = OpsFleet.EVIDENCE, lease = "12h", resultLease = "12h",
                description = "Closes an incident the risk panel rejected as rejected, with the evidence "
                        + "gathered up to the decision; writes nothing for an approved decision")
        public IncidentRecord closeRejected(RemediationDecision decision) {
            if (RiskPanel.APPROVE.equals(decision.outcome())) {
                return null;    // the receipt closes an approved incident
            }
            awaitReviews(decision.incidentId());
            return record(decision.incidentId(), REJECTED);
        }

        /** The decision is written once all ballots are in, and each review precedes its ballot; let the replica catch up. */
        private void awaitReviews(String incidentId) {
            long deadline = System.nanoTime() + REVIEW_WAIT.toNanos();
            while (reviews(incidentId) < RiskPanel.QUORUM && System.nanoTime() < deadline) {
                try {
                    Thread.sleep(100);
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                    return;
                }
            }
        }

        private int reviews(String incidentId) {
            return evidence.readAll(Template.of(RiskReview.class).where("incidentId", eq(incidentId)), 50).size();
        }

        private IncidentRecord record(String id, String outcome) {
            List<String> lines = new ArrayList<>();
            lines.addAll(issued(Telemetry.class, id, t -> "Telemetry · " + t.asset() + " " + t.metric() + "="
                    + t.value() + " " + t.unit()));
            lines.addAll(issued(Diagnosis.class, id, d -> "Diagnosis · " + d.cause() + " (confidence "
                    + d.confidence() + ")"));
            lines.addAll(issued(RemediationProposal.class, id, p -> "Proposal · " + p.action() + " · reversible: "
                    + p.reversible()));
            lines.addAll(issued(RiskReview.class, id, r -> "Review · " + r.judge() + " voted " + r.option() + ": "
                    + r.reason()));
            lines.addAll(issued(RemediationDecision.class, id, d -> "Decision · " + d.outcome() + " · tally "
                    + d.tally() + " · counted per " + d.countedPer()));
            lines.addAll(issued(OperatorApproval.class, id, a -> "Approval · " + a.operator() + ": " + a.note()));
            lines.addAll(issued(RemediationReceipt.class, id, r -> "Receipt · " + r.action() + " · executed by "
                    + r.executedBy() + " · log index " + r.commitIndex()));
            return new IncidentRecord(id, outcome, List.copyOf(lines));
        }

        private <T> List<String> issued(Class<T> type, String incidentId, Function<T, String> describe) {
            return evidence.readAllIssued(Template.of(type).where("incidentId", eq(incidentId)), 50).stream()
                    .map(i -> describe.apply(i.entry()) + " · by " + i.issuer().localName() + " ("
                            + i.attestation() + ")")
                    .toList();
        }
    }
}
