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
import ai.badmonkey.agentspaces.agent.annotation.SpaceNotify;
import ai.badmonkey.agentspaces.agent.annotation.SpaceRef;
import ai.badmonkey.agentspaces.api.space.Space;
import ai.badmonkey.agentspaces.api.space.Template;
import ai.badmonkey.agentspaces.opscenter.domain.Incidents.Diagnosis;
import ai.badmonkey.agentspaces.opscenter.domain.Incidents.RemediationProposal;
import ai.badmonkey.agentspaces.opscenter.domain.Incidents.Telemetry;
import ai.badmonkey.agentspaces.opscenter.fleet.OpsFleet;
import org.springframework.ai.chat.client.ChatClient;

import java.util.List;
import java.util.stream.Collectors;

import static ai.badmonkey.agentspaces.api.space.Matchers.eq;

/**
 * The remediation planner. The diagnosis is its cue; the proposal is its result. It is a
 * reaction, not a take, because a proposal is cheap to recompute and every planner
 * should see every diagnosis. The model decides whether the action is reversible, and
 * that flag is what the risk panel argues about.
 */
@AgentSpec(name = "remediation", description = "Proposes a remediation for a diagnosed incident",
        goals = {"propose remediations"})
public final class Remediation {

    private static final String SYSTEM = """
            You plan remediations for an operations center. Given a diagnosis and telemetry, propose one
            concrete action, say why, and say whether it can be undone. Answer in the requested JSON only.""";

    @SpaceRef(OpsFleet.EVIDENCE)
    Space evidence;

    private final String name;
    private final ChatClient chat;

    public Remediation(String name, ChatClient chat) {
        this.name = name;
        this.chat = chat;
    }

    @SpaceNotify(space = OpsFleet.EVIDENCE, lease = "12h", resultLease = "12h",
            description = "Proposes one remediation for a diagnosed incident, with a rationale and whether "
                    + "it can be undone")
    public RemediationProposal propose(Diagnosis diagnosis) {
        List<Telemetry> readings = evidence.readAll(
                Template.of(Telemetry.class).where("incidentId", eq(diagnosis.incidentId())), 20);
        String telemetry = readings.stream()
                .map(t -> t.asset() + " " + t.metric() + "=" + t.value() + " " + t.unit())
                .collect(Collectors.joining("; "));
        Plan plan = chat.prompt()
                .system(SYSTEM)
                .user("Diagnosis for " + diagnosis.incidentId() + " (confidence " + diagnosis.confidence() + "): "
                        + diagnosis.cause() + "\nTelemetry: " + telemetry)
                .call()
                .entity(Plan.class);
        if (plan == null) {
            return null;    // nothing to propose; a null reaction writes nothing
        }
        return new RemediationProposal(diagnosis.incidentId(), proposalId(diagnosis.incidentId()), plan.action(),
                plan.rationale(), plan.reversible(), name);
    }

    /** One proposal per incident in this demo, so the id is derived. */
    public static String proposalId(String incidentId) {
        return "prop-" + incidentId;
    }

    public record Plan(String action, String rationale, boolean reversible) {
    }
}
