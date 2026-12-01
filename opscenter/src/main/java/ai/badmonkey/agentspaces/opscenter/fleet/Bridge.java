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
package ai.badmonkey.agentspaces.opscenter.fleet;

import ai.badmonkey.agentspaces.agent.remote.RemoteAction;
import ai.badmonkey.agentspaces.agent.remote.RemoteActions;
import ai.badmonkey.agentspaces.api.space.Lease;
import ai.badmonkey.agentspaces.api.space.Space;
import ai.badmonkey.agentspaces.embabel.EmbabelRemoteActions;
import ai.badmonkey.agentspaces.opscenter.domain.Incidents.Diagnosis;
import ai.badmonkey.agentspaces.opscenter.domain.Incidents.Incident;
import ai.badmonkey.agentspaces.opscenter.domain.Incidents.IncidentRecord;
import ai.badmonkey.agentspaces.opscenter.domain.Incidents.OperatorApproval;
import ai.badmonkey.agentspaces.opscenter.domain.Incidents.RemediationOrder;
import ai.badmonkey.agentspaces.opscenter.domain.Incidents.RemediationProposal;
import ai.badmonkey.agentspaces.opscenter.domain.Incidents.RemediationReceipt;
import ai.badmonkey.agentspaces.opscenter.domain.Incidents.Telemetry;

import java.time.Duration;
import java.util.Map;
import java.util.Optional;

/**
 * The planner's view of the fleet. {@link RemoteActions} turns the fleet's AgentCards into
 * invocable actions: invoking the triage action writes an {@link Incident} into the
 * incidents space and waits for the {@link Diagnosis} that shares its {@code incidentId}.
 * {@link EmbabelRemoteActions} wraps those as a generated Embabel {@code @Agent} with one
 * typed {@code @Action} per card, so Embabel's GOAP planner can chain a specialist it
 * cannot reach on its own. If a triage worker dies mid-call, the lease lapses, another
 * worker finishes, and the planner's call still returns.
 */
public final class Bridge {

    public static final Duration INVOKE_TIMEOUT = Duration.ofSeconds(90);
    public static final String AGENT_NAME = "opsCenterFleet";

    /**
     * The space each agent writes its result into, by result type, which is where an invocation
     * must wait for it: RemoteActions waits in the input's space unless told otherwise. Every
     * action the fleet's cards generate has its output here. Triage, assets, remediation, the
     * officer, the executors and the recorder answer in evidence; the dispatcher answers in
     * actions, so the planner holds that space too.
     */
    public static final Map<Class<?>, String> RESULT_SPACES = Map.of(
            Diagnosis.class, OpsFleet.EVIDENCE,             // Triage
            Telemetry.class, OpsFleet.EVIDENCE,             // Assets
            RemediationProposal.class, OpsFleet.EVIDENCE,   // Remediation
            OperatorApproval.class, OpsFleet.EVIDENCE,      // WatchOfficer
            RemediationOrder.class, OpsFleet.ACTIONS,       // Dispatcher: resultSpace = actions
            RemediationReceipt.class, OpsFleet.EVIDENCE,    // Executor
            IncidentRecord.class, OpsFleet.EVIDENCE);       // Recorder, both of its closes

    private Bridge() {
    }

    public static RemoteActions remoteActions(OpsFleet.Peer planner) {
        Map<String, Space> spaces = Map.of(OpsFleet.INCIDENTS, planner.space(OpsFleet.INCIDENTS),
                OpsFleet.EVIDENCE, planner.space(OpsFleet.EVIDENCE),
                OpsFleet.ACTIONS, planner.space(OpsFleet.ACTIONS));
        RemoteActions remote = new RemoteActions(planner.discovery(), planner.peerId(), spaces)
                .writeLease(Lease.of(Duration.ofHours(1)))
                .route(Incident.class, OpsFleet.INCIDENTS);
        RESULT_SPACES.forEach(remote::resultsIn);
        return remote;
    }

    public static EmbabelRemoteActions bridge(RemoteActions remote) {
        return new EmbabelRemoteActions(remote, INVOKE_TIMEOUT, AGENT_NAME,
                "The operations center fleet's advertised skills: triage, assets, remediation, "
                        + "dispatch, officer review, execution and recording");
    }

    /** Cards arrive by gossip, so wait for the actions before planning over them. */
    public static int awaitActions(RemoteActions remote, int atLeast, Duration timeout) throws InterruptedException {
        long deadline = System.nanoTime() + timeout.toNanos();
        while (System.nanoTime() < deadline && remote.available().size() < atLeast) {
            Thread.sleep(200);
        }
        return remote.available().size();
    }

    /**
     * Waits for the one action a plan needs. The bridge generates its agent from the actions
     * available at that moment, so bridge only once the card you plan over has arrived.
     */
    public static Optional<RemoteAction> awaitAction(RemoteActions remote, Class<?> inputType, Class<?> outputType,
                                                     Duration timeout) throws InterruptedException {
        long deadline = System.nanoTime() + timeout.toNanos();
        while (System.nanoTime() < deadline) {
            Optional<RemoteAction> found = remote.consuming(inputType).stream()
                    .filter(a -> outputType.equals(a.outputType())).findFirst();
            if (found.isPresent()) {
                return found;
            }
            Thread.sleep(200);
        }
        return Optional.empty();
    }

    /** The triage action: an incident in, a diagnosis out. */
    public static Optional<RemoteAction> awaitTriage(RemoteActions remote, Duration timeout) throws InterruptedException {
        return awaitAction(remote, Incident.class, Diagnosis.class, timeout);
    }
}
