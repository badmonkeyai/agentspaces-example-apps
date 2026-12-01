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
import ai.badmonkey.agentspaces.agent.annotation.SpaceRef;
import ai.badmonkey.agentspaces.agent.annotation.SpaceTake;
import ai.badmonkey.agentspaces.api.space.Space;
import ai.badmonkey.agentspaces.api.space.Template;
import ai.badmonkey.agentspaces.opscenter.domain.Incidents.Diagnosis;
import ai.badmonkey.agentspaces.opscenter.domain.Incidents.Incident;
import ai.badmonkey.agentspaces.opscenter.domain.Incidents.Telemetry;
import ai.badmonkey.agentspaces.opscenter.fleet.OpsFleet;
import org.springframework.ai.chat.client.ChatClient;

import java.util.List;
import java.util.Objects;
import java.util.stream.Collectors;

import static ai.badmonkey.agentspaces.api.space.Matchers.eq;

/**
 * The kill-tolerant model worker. {@code @SpaceTake} claims an {@link Incident} under a
 * lease, the method asks a Spring AI {@link ChatClient} for a structured reading, and the
 * returned {@link Diagnosis} is written to the evidence space when the take completes.
 * Kill the process mid-method and nothing completes: the lease lapses and the incident
 * reappears for the other triage peer. Delivery is at least once, and a diagnosis is
 * idempotent, so a rare duplicate costs a model call and nothing else.
 */
@AgentSpec(name = "triage", description = "Diagnoses an incident from its summary and the telemetry on the record",
        goals = {"diagnose incidents"})
public final class Triage {

    /** Something to do before the model is consulted. The demo uses it to arrange a crash. */
    @FunctionalInterface
    public interface Hook {
        Hook NONE = (worker, incident) -> { };

        void beforeThinking(String worker, Incident incident);
    }

    private static final String SYSTEM = """
            You are the triage specialist in an operations center. Given an incident summary and the
            telemetry on record, state the most likely root cause in one sentence and your confidence
            between 0 and 1. Answer in the requested JSON shape only.""";

    @SpaceRef(OpsFleet.EVIDENCE)
    Space evidence;

    private final String name;
    private final ChatClient chat;
    private final Hook hook;

    public Triage(String name, ChatClient chat, Hook hook) {
        this.name = Objects.requireNonNull(name, "name");
        this.chat = Objects.requireNonNull(chat, "chat");
        this.hook = Objects.requireNonNull(hook, "hook");
    }

    @SpaceTake(space = OpsFleet.INCIDENTS, lease = "15s", pollTimeout = "300ms",
            resultSpace = OpsFleet.EVIDENCE, resultLease = "12h",
            description = "Diagnoses an incident: reads the telemetry on record, asks the model for the most "
                    + "likely cause and a confidence, and writes the Diagnosis to the evidence space")
    public Diagnosis diagnose(Incident incident) {
        hook.beforeThinking(name, incident);
        List<Telemetry> readings = evidence.readAll(
                Template.of(Telemetry.class).where("incidentId", eq(incident.incidentId())), 20);
        String telemetry = readings.isEmpty() ? "none yet" : readings.stream()
                .map(t -> t.asset() + " " + t.metric() + "=" + t.value() + " " + t.unit())
                .collect(Collectors.joining("; "));
        Reading reading = chat.prompt()
                .system(SYSTEM)
                .user("Incident " + incident.incidentId() + " from " + incident.source() + " (severity "
                        + incident.severity() + "): " + incident.summary() + "\nTelemetry: " + telemetry)
                .call()
                .entity(Reading.class);
        if (reading == null) {
            throw new IllegalStateException("the model returned no reading for " + incident.incidentId());
        }
        return new Diagnosis(incident.incidentId(), reading.cause(), reading.confidence(), name);
    }

    /** What the model is asked for. Spring AI appends this record's schema to the prompt. */
    public record Reading(String cause, double confidence) {
    }
}
