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
package ai.badmonkey.agentspaces.opscenter.domain;

import java.util.List;

/**
 * The nouns of the operations center. Every record is a plain Java record, every one
 * carries the {@code incidentId} it belongs to, and that shared field is what ties a
 * result back to its request: for the agents (templates filter on it), for the
 * recorder (the evidence chain is "everything issued about this incident"), and for
 * the Embabel bridge (result correlation matches shared record components).
 */
public final class Incidents {

    private Incidents() {
    }

    /** What lands on the board. Written by a monitor, a person at the console, or a planner. */
    public record Incident(String incidentId, String source, String summary, String severity) {
    }

    /** A reading an asset agent supplies about the affected system. */
    public record Telemetry(String incidentId, String asset, String metric, double value, String unit,
                            String capturedBy) {
    }

    /** The triage agent's conclusion, produced with a model from the summary and the telemetry. */
    public record Diagnosis(String incidentId, String cause, double confidence, String diagnosedBy) {
    }

    /** What the remediation planner proposes. Whether it can be undone drives how much coordination it gets. */
    public record RemediationProposal(String incidentId, String proposalId, String action, String rationale,
                                      boolean reversible, String proposedBy) {
    }

    /** One judge's reasoning, kept on the record beside its signed ballot. */
    public record RiskReview(String incidentId, String proposalId, String judge, String option, String reason) {
    }

    /** The outcome of the risk panel's quorum vote, with the tally anyone can recount. */
    public record RemediationDecision(String incidentId, String proposalId, String outcome, String tally,
                                      String countedPer) {
    }

    /** A person's approval. A signed note like any other, and the gate before the irreversible step. */
    public record OperatorApproval(String incidentId, String proposalId, String operator, String note) {
    }

    /** The order on the ordered space. Exactly one executor completes it. */
    public record RemediationOrder(String incidentId, String proposalId, String orderId, String action) {
    }

    /** Proof of execution: who ran it and where the Raft log committed the take. */
    public record RemediationReceipt(String incidentId, String orderId, String action, String executedBy,
                                     long commitIndex) {
    }

    /** The closed incident: outcome plus every piece of evidence, each line naming its signer. */
    public record IncidentRecord(String incidentId, String outcome, List<String> evidence) {
    }
}
