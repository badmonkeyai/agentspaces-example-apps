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
import ai.badmonkey.agentspaces.opscenter.domain.Incidents.Incident;
import ai.badmonkey.agentspaces.opscenter.domain.Incidents.Telemetry;
import ai.badmonkey.agentspaces.opscenter.fleet.OpsFleet;

import java.util.Map;

/**
 * The asset agent: it fronts the monitored systems. It reacts to every incident without
 * consuming it ({@code @SpaceNotify}) and writes the reading the affected asset reports.
 * In a real center this is a connector peer with an AssetCard per system; here the
 * readings are a table, which is enough to show the choreography.
 */
@AgentSpec(name = "assets", description = "Supplies telemetry for the asset named in an incident",
        goals = {"supply telemetry"})
public final class Assets {

    private record Reading(String metric, double value, String unit) {
    }

    private static final Map<String, Reading> READINGS = Map.of(
            "db-primary", new Reading("disk.used.percent", 98.4, "%"),
            "checkout-api", new Reading("p99.latency.ms", 2350, "ms"),
            "auth-gateway", new Reading("error.rate.percent", 12.5, "%"),
            "payments-vault", new Reading("key.public.exposures", 1, "count"));

    private final String name;

    public Assets(String name) {
        this.name = name;
    }

    @SpaceNotify(space = OpsFleet.INCIDENTS, lease = "12h", resultSpace = OpsFleet.EVIDENCE, resultLease = "12h",
            description = "Reports the current reading of the incident's asset as Telemetry in the evidence space")
    public Telemetry sample(Incident incident) {
        Reading reading = READINGS.getOrDefault(incident.source(), new Reading("heartbeat", 1, "count"));
        return new Telemetry(incident.incidentId(), incident.source(), reading.metric(), reading.value(),
                reading.unit(), name);
    }
}
