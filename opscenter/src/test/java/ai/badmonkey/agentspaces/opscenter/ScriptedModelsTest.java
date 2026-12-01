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
package ai.badmonkey.agentspaces.opscenter;

import ai.badmonkey.agentspaces.opscenter.agents.Remediation;
import ai.badmonkey.agentspaces.opscenter.agents.RiskPanel;
import ai.badmonkey.agentspaces.opscenter.agents.Triage;
import ai.badmonkey.agentspaces.opscenter.models.Models;
import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

/** The scripted models answer through Spring AI's structured-output path, the same one a live model uses. */
class ScriptedModelsTest {

    private final Models models = Models.scripted(Duration.ZERO);

    @Test
    void triageBindsAReading() {
        Triage.Reading reading = models.worker("triage").prompt()
                .user("Incident INC-1 from db-primary: disk usage alarm").call().entity(Triage.Reading.class);
        assertThat(reading.cause()).contains("db-primary");
        assertThat(reading.confidence()).isEqualTo(0.86);
    }

    @Test
    void remediationMarksTheFailoverIrreversible() {
        Remediation.Plan plan = models.chat("remediation").prompt()
                .user("Diagnosis: the data volume on db-primary is full").call().entity(Remediation.Plan.class);
        assertThat(plan.reversible()).isFalse();
        assertThat(plan.action()).contains("standby");
    }

    @Test
    void theChangeControlJudgeDissentsOnIrreversibleActions() {
        RiskPanel.Judge.Verdict change = models.chat("judge-change").prompt()
                .user("Proposal: fail over. Reversible: no. Options: approve, reject").call()
                .entity(RiskPanel.Judge.Verdict.class);
        RiskPanel.Judge.Verdict ops = models.chat("judge-ops").prompt()
                .user("Proposal: fail over. Reversible: no. Options: approve, reject").call()
                .entity(RiskPanel.Judge.Verdict.class);
        assertThat(change.option()).isEqualTo("reject");
        assertThat(ops.option()).isEqualTo("approve");
    }

    @Test
    void anIrreversibleCredentialPurgeIsRejectedByTwoOfThreeJudges() {
        String proposal = "Proposal: Approve remediation for INC-4: Revoke the exposed service credential and purge it "
                + "from the repository history. Reversible: no. Options: approve, reject";
        String security = models.chat("judge-security").prompt().user(proposal).call()
                .entity(RiskPanel.Judge.Verdict.class).option();
        String change = models.chat("judge-change").prompt().user(proposal).call()
                .entity(RiskPanel.Judge.Verdict.class).option();
        String ops = models.chat("judge-ops").prompt().user(proposal).call()
                .entity(RiskPanel.Judge.Verdict.class).option();
        assertThat(List.of(security, change, ops)).containsExactly("reject", "reject", "approve");
    }

    @Test
    void anExposedKeyIsDiagnosedAndPlannedAsIrreversible() {
        Triage.Reading reading = models.worker("triage").prompt()
                .user("Incident INC-4 from payments-vault (severity critical): service account key exposed in a public repository")
                .call().entity(Triage.Reading.class);
        assertThat(reading.cause()).contains("public repository");
        Remediation.Plan plan = models.chat("remediation").prompt()
                .user("Diagnosis for INC-4 (confidence 0.81): " + reading.cause()).call().entity(Remediation.Plan.class);
        assertThat(plan.reversible()).isFalse();
        assertThat(plan.action()).contains("credential");
    }
}
