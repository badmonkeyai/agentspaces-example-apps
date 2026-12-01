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

import ai.badmonkey.agentspaces.agent.remote.RemoteAction;
import ai.badmonkey.agentspaces.agent.remote.RemoteActions;
import ai.badmonkey.agentspaces.api.space.Lease;
import ai.badmonkey.agentspaces.api.space.Space;
import ai.badmonkey.agentspaces.api.space.Template;
import ai.badmonkey.agentspaces.console.FleetCommander;
import ai.badmonkey.agentspaces.embabel.EmbabelRemoteActions;
import ai.badmonkey.agentspaces.opscenter.agents.Remediation;
import ai.badmonkey.agentspaces.opscenter.domain.Incidents.Diagnosis;
import ai.badmonkey.agentspaces.opscenter.domain.Incidents.Incident;
import ai.badmonkey.agentspaces.opscenter.domain.Incidents.IncidentRecord;
import ai.badmonkey.agentspaces.opscenter.domain.Incidents.OperatorApproval;
import ai.badmonkey.agentspaces.opscenter.domain.Incidents.RemediationDecision;
import ai.badmonkey.agentspaces.opscenter.domain.Incidents.RemediationOrder;
import ai.badmonkey.agentspaces.opscenter.domain.Incidents.RemediationProposal;
import ai.badmonkey.agentspaces.opscenter.domain.Incidents.RemediationReceipt;
import ai.badmonkey.agentspaces.opscenter.domain.Incidents.RiskReview;
import ai.badmonkey.agentspaces.opscenter.domain.Incidents.Telemetry;
import ai.badmonkey.agentspaces.opscenter.fleet.Bridge;
import ai.badmonkey.agentspaces.opscenter.fleet.OpsFleet;
import ai.badmonkey.agentspaces.opscenter.fleet.Watchtower;
import ai.badmonkey.agentspaces.opscenter.models.Models;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;

import java.io.IOException;
import java.lang.reflect.Method;
import java.net.ServerSocket;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.function.Supplier;
import java.util.stream.Collectors;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * The flagship scenario, end to end, over real loopback TCP peers with scripted models.
 * No network, no keys, wall clock throughout.
 */
class OpsCenterFleetTest {

    /** The demo's liveness ceilings (OpsCenter.ceiling): scaled by -Dopscenter.wait.scale, default 3. */
    private static Duration ceiling(int seconds) {
        return OpsCenter.ceiling(seconds);
    }


    @Test
    @Timeout(1200)
    void theCenterSurvivesAWorkerDeathDisagreesDecidesApprovesAndExecutesOnce() throws Exception {
        Models models = Models.scripted(Duration.ofMillis(150));
        OpsCenter.Options options = new OpsCenter.Options(true, Duration.ofMillis(300), freePortBlock(12), 0, true);
        try (OpsCenter.Seating ops = OpsCenter.board(models, options)) {
            Thread.sleep(2500);
            Space evidence = ops.console().space(OpsFleet.EVIDENCE);

            // Act one: the incident lands, triage-a takes it, and we kill triage-a.
            OpsCenter.raise(ops.console(), "INC-1", "db-primary", "disk usage alarm: data volume at 98 percent", "high");
            assertThat(ops.crash().awaitTake(ceiling(30))).as("a worker took the incident").isTrue();
            String victim = ops.crash().victim();
            String survivor = victim.equals("triage-a") ? "triage-b" : "triage-a";
            ops.crash().kill();
            ops.peer(victim).close();

            Diagnosis diagnosis = OpsCenter.await(() -> OpsCenter.first(evidence, Diagnosis.class, "INC-1"),
                    ceiling(120)).orElseThrow();
            assertThat(diagnosis.diagnosedBy()).as("the surviving worker finished the job").isEqualTo(survivor);
            assertThat(diagnosis.cause()).contains("db-primary");

            // Act two: the proposal is irreversible, the change-control judge dissents, the quorum approves.
            RemediationProposal proposal = OpsCenter.await(
                    () -> OpsCenter.first(evidence, RemediationProposal.class, "INC-1"), ceiling(60))
                    .orElseThrow();
            assertThat(proposal.reversible()).isFalse();

            RemediationDecision decision = OpsCenter.await(
                    () -> OpsCenter.first(evidence, RemediationDecision.class, "INC-1"), ceiling(60))
                    .orElseThrow();
            assertThat(decision.outcome()).isEqualTo("approve");
            assertThat(decision.tally()).contains("approve=2").contains("reject=1");

            List<RiskReview> reviews = OpsCenter.await(() -> {
                List<RiskReview> found = OpsCenter.readAll(evidence, RiskReview.class, "INC-1");
                return found.size() >= 3 ? Optional.of(found) : Optional.<List<RiskReview>>empty();
            }, ceiling(30)).orElseThrow();
            assertThat(reviews).extracting(RiskReview::judge)
                    .containsExactlyInAnyOrder("judge-security", "judge-change", "judge-ops");
            assertThat(reviews).filteredOn(r -> r.judge().equals("judge-change"))
                    .extracting(RiskReview::option).containsExactly("reject");

            // Act three: the officer approves, exactly one executor runs it, the recorder closes it.
            OperatorApproval approval = OpsCenter.await(
                    () -> OpsCenter.first(evidence, OperatorApproval.class, "INC-1"), ceiling(60))
                    .orElseThrow();
            assertThat(approval.operator()).isEqualTo("watch-officer");

            IncidentRecord record = OpsCenter.await(() -> OpsCenter.first(evidence, IncidentRecord.class, "INC-1"),
                    ceiling(120)).orElseThrow();
            assertThat(record.outcome()).isEqualTo("remediated");
            assertThat(record.evidence()).anySatisfy(line -> assertThat(line).startsWith("Telemetry"));
            assertThat(record.evidence()).anySatisfy(line -> assertThat(line).contains("judge-change voted reject"));
            assertThat(record.evidence()).anySatisfy(line -> assertThat(line).startsWith("Approval"));
            assertThat(record.evidence()).anySatisfy(line -> assertThat(line).startsWith("Receipt"));
            assertThat(record.evidence()).allSatisfy(line -> assertThat(line).contains(" · by "));

            Thread.sleep(2000);     // let any duplicate surface before counting
            assertThat(OpsCenter.readAll(evidence, RemediationReceipt.class, "INC-1"))
                    .as("the ordered log commits exactly one executor").hasSize(1);

            // The routine path: reversible, unanimous, still exactly once.
            OpsCenter.raise(ops.console(), "INC-2", "checkout-api", "p99 latency over 2 seconds", "medium");
            RemediationDecision routine = OpsCenter.await(
                    () -> OpsCenter.first(evidence, RemediationDecision.class, "INC-2"), ceiling(120))
                    .orElseThrow();
            assertThat(routine.outcome()).isEqualTo("approve");
            assertThat(routine.tally()).contains("approve=3").doesNotContain("reject=1");
            OpsCenter.await(() -> OpsCenter.first(evidence, IncidentRecord.class, "INC-2"), ceiling(120))
                    .orElseThrow();
            Thread.sleep(2000);
            assertThat(OpsCenter.readAll(evidence, RemediationReceipt.class, "INC-2")).hasSize(1);

            // The planner seat: the fleet's cards become invocable actions, and a generated agent.
            RemoteActions remote = Bridge.remoteActions(ops.planner());
            RemoteAction triage = Bridge.awaitTriage(remote, ceiling(30)).orElseThrow();
            Optional<Diagnosis> remoteDiagnosis = triage.invoke(
                    new Incident("INC-3", "auth-gateway", "error rate above 10 percent", "high"),
                    Diagnosis.class, ceiling(90));
            assertThat(remoteDiagnosis).isPresent();
            assertThat(remoteDiagnosis.orElseThrow().incidentId()).isEqualTo("INC-3");

            EmbabelRemoteActions bridge = Bridge.bridge(remote);
            Object fleetAgent = bridge.agentInstance().orElseThrow();
            assertThat(Arrays.stream(fleetAgent.getClass().getMethods()).map(Method::getName))
                    .contains("triage_Incident");

            // Every generated action awaits its result in the space its agent writes to, and says what it does.
            Map<String, String> resultSpaces = Map.of(
                    "triage_Incident", OpsFleet.EVIDENCE,
                    "assets_Incident", OpsFleet.EVIDENCE,
                    "remediation_Diagnosis", OpsFleet.EVIDENCE,
                    "dispatcher_OperatorApproval", OpsFleet.ACTIONS,
                    "watch-officer_RemediationDecision", OpsFleet.EVIDENCE,
                    "recorder_RemediationReceipt", OpsFleet.EVIDENCE,
                    "recorder_RemediationDecision", OpsFleet.EVIDENCE,
                    "executor_RemediationOrder", OpsFleet.EVIDENCE);
            Supplier<Set<String>> names = () -> remote.available().stream().map(RemoteAction::name).collect(Collectors.toSet());
            Set<String> generated = OpsCenter.await(
                    () -> Optional.of(names.get()).filter(n -> n.containsAll(resultSpaces.keySet())),
                    ceiling(30)).orElseGet(names);
            assertThat(generated).as("an action with no entry in the table above would wait in the wrong space")
                    .isEqualTo(resultSpaces.keySet());
            for (RemoteAction action : remote.available()) {
                assertThat(action.resultSpace()).as(action.name())
                        .isSameAs(ops.planner().space(resultSpaces.get(action.name())));
                assertThat(action.declared().orElseThrow().description()).as(action.name() + " description")
                        .isNotBlank();
            }
            RemoteAction assets = remote.consuming(Incident.class).stream()
                    .filter(a -> a.name().equals("assets_Incident")).findFirst().orElseThrow();
            assertThat(assets.invoke(new Incident("INC-5", "checkout-api", "p99 latency over 2 seconds", "medium"),
                    Telemetry.class, ceiling(30)))
                    .as("the assets action finds its Telemetry in evidence, not in incidents").isPresent();
        }
    }

    /**
     * The panel binds the person. With a person at the console (no simulated officer), an incident the
     * quorum rejects is closed as rejected, the console refuses to approve it, and an approval entry
     * written around the console and the planner's dispatcher action write no order either. An incident
     * the quorum approves waits for the person, then runs once. The console's Incidents panel shows
     * the stage of every incident throughout, including after triage has taken it off the board.
     */
    @Test
    @Timeout(1200)
    void aRemediationTheQuorumRejectedNeverExecutesOnAHumanApproval() throws Exception {
        Models models = Models.scripted(Duration.ofMillis(100));
        OpsCenter.Options options = new OpsCenter.Options(false, Duration.ofMillis(300), freePortBlock(12), 0, false);
        try (OpsCenter.Seating ops = OpsCenter.board(models, options)) {
            Thread.sleep(2500);
            Space evidence = ops.console().space(OpsFleet.EVIDENCE);
            Space actions = ops.console().space(OpsFleet.ACTIONS);
            Console console = new Console(ops.consolePort());

            OpsCenter.raise(ops.console(), "INC-4", "payments-vault", "service account key exposed in a public repository", "critical");
            OpsCenter.raise(ops.console(), "INC-6", "checkout-api", "p99 latency over 2 seconds", "medium");
            OpsCenter.raise(ops.console(), "INC-7", "checkout-api", "p99 latency over 2 seconds", "medium");

            // The quorum rejects the irreversible credential purge, and the incident closes as rejected.
            RemediationDecision rejection = OpsCenter.await(
                    () -> OpsCenter.first(evidence, RemediationDecision.class, "INC-4"), ceiling(60)).orElseThrow();
            assertThat(rejection.outcome()).isEqualTo("reject");
            assertThat(rejection.tally()).contains("approve=1").contains("reject=2");
            IncidentRecord rejected = OpsCenter.await(() -> OpsCenter.first(evidence, IncidentRecord.class, "INC-4"),
                    ceiling(30)).orElseThrow();
            assertThat(rejected.outcome()).isEqualTo("rejected");
            assertThat(rejected.evidence()).anySatisfy(line -> assertThat(line).startsWith("Decision · reject"));
            assertThat(rejected.evidence()).filteredOn(line -> line.startsWith("Review")).hasSize(3);
            assertThat(rejected.evidence()).noneSatisfy(line -> assertThat(line).startsWith("Approval"));
            assertThat(rejected.evidence()).noneSatisfy(line -> assertThat(line).startsWith("Receipt"));

            // The console refuses the approval, says why, and audits the refusal.
            Console.Reply refused = console.approve("INC-4", "approve it anyway");
            assertThat(refused.status()).isEqualTo(400);
            assertThat(refused.body()).contains("\"ok\":false").contains("the risk panel rejected INC-4").contains("reject=2");
            assertThat(console.approve("INC-99", "no such incident").body()).contains("has not decided on INC-99");
            assertThat(ops.console().space(OpsFleet.AUDIT).readAll(Template.of(FleetCommander.C2Record.class), 50))
                    .anySatisfy(record -> {
                        assertThat(record.action()).isEqualTo("approve-remediation refused");
                        assertThat(record.detail()).contains("INC-4");
                    });

            // An approval written around the console reaches the dispatcher, which refuses it too, whoever wrote it.
            evidence.write(new OperatorApproval("INC-4", Remediation.proposalId("INC-4"), "stray", "written around the console"),
                    Lease.of(Duration.ofHours(1)));
            RemoteActions remote = Bridge.remoteActions(ops.planner());
            RemoteAction dispatcher = OpsCenter.await(() -> remote.consuming(OperatorApproval.class).stream()
                    .filter(a -> a.name().equals("dispatcher_OperatorApproval")).findFirst(), ceiling(30)).orElseThrow();
            assertThat(dispatcher.invoke(new OperatorApproval("INC-4", Remediation.proposalId("INC-4"), "planner",
                    "through the dispatcher action"), RemediationOrder.class, Duration.ofSeconds(4)))
                    .as("the dispatcher answers a rejected incident with no order").isEmpty();
            assertThat(OpsCenter.readAll(actions, RemediationOrder.class, "INC-4")).isEmpty();
            assertThat(OpsCenter.readAll(evidence, RemediationReceipt.class, "INC-4")).isEmpty();

            // A staffed center waits: the panel approves INC-6 and nothing runs until a person approves.
            RemediationDecision approved = OpsCenter.await(
                    () -> OpsCenter.first(evidence, RemediationDecision.class, "INC-6"), ceiling(60)).orElseThrow();
            assertThat(approved.outcome()).isEqualTo("approve");
            String decided = "decided: approve (" + approved.tally() + ")";
            assertThat(OpsCenter.await(() -> console.stage("INC-6").filter(decided::equals), ceiling(10)))
                    .as("the Incidents panel still shows INC-6 after triage took it off the board").isPresent();
            assertThat(console.row("INC-6")).containsEntry("source", "checkout-api").containsEntry("severity", "medium");
            Thread.sleep(1500);
            assertThat(OpsCenter.readAll(evidence, OperatorApproval.class, "INC-6")).isEmpty();
            assertThat(console.approve("INC-6", "approved from the console").status()).isEqualTo(200);
            IncidentRecord record = OpsCenter.await(() -> OpsCenter.first(evidence, IncidentRecord.class, "INC-6"),
                    ceiling(60)).orElseThrow();
            assertThat(record.outcome()).isEqualTo("remediated");
            assertThat(record.evidence()).anySatisfy(line -> assertThat(line).startsWith("Approval · operator:"));

            // The planner's dispatcher action does the same for INC-7, and its order is awaited in the actions space.
            RemediationDecision second = OpsCenter.await(
                    () -> OpsCenter.first(evidence, RemediationDecision.class, "INC-7"), ceiling(60)).orElseThrow();
            assertThat(second.outcome()).isEqualTo("approve");
            assertThat(dispatcher.invoke(new OperatorApproval("INC-7", Remediation.proposalId("INC-7"), "planner",
                    "through the dispatcher action"), RemediationOrder.class, ceiling(30)))
                    .as("the dispatcher's order arrives in the actions space").isPresent();

            OpsCenter.await(() -> OpsCenter.first(evidence, IncidentRecord.class, "INC-7"), ceiling(60)).orElseThrow();
            Thread.sleep(2000);
            for (String id : List.of("INC-6", "INC-7")) {
                assertThat(OpsCenter.readAll(evidence, RemediationReceipt.class, id)).as(id + " receipts").hasSize(1);
            }
            assertThat(OpsCenter.readAll(evidence, RemediationReceipt.class, "INC-4")).isEmpty();
            assertThat(console.stages()).containsEntry("INC-4", "closed: rejected").containsEntry("INC-6", "closed: remediated")
                    .containsEntry("INC-7", "closed: remediated");
        }
    }

    /** The fleet console over HTTP: the Incidents panel, and the approve command with the operator token. */
    private static final class Console {

        record Reply(int status, String body) {
        }

        private final HttpClient http = HttpClient.newHttpClient();
        private final ObjectMapper json = new ObjectMapper();
        private final String base;

        Console(int port) {
            this.base = "http://127.0.0.1:" + port;
        }

        Reply approve(String incidentId, String note) throws Exception {
            String body = json.writeValueAsString(Map.of("args", Map.of("incidentId", incidentId, "note", note)));
            HttpResponse<String> response = http.send(HttpRequest.newBuilder(URI.create(base + "/api/v1/commands/approve-remediation"))
                    .header("Authorization", "Bearer " + Watchtower.OPERATOR_TOKEN).header("Content-Type", "application/json")
                    .POST(HttpRequest.BodyPublishers.ofString(body)).build(), HttpResponse.BodyHandlers.ofString());
            return new Reply(response.statusCode(), response.body());
        }

        @SuppressWarnings("unchecked")
        List<Map<String, Object>> panel() throws Exception {
            HttpResponse<String> response = http.send(HttpRequest.newBuilder(URI.create(base + "/api/v1/panels/incidents/data")).build(),
                    HttpResponse.BodyHandlers.ofString());
            return json.readValue(response.body(), List.class);
        }

        Map<String, Object> row(String incidentId) throws Exception {
            return panel().stream().filter(r -> incidentId.equals(r.get("incidentId"))).findFirst().orElse(Map.of());
        }

        Optional<String> stage(String incidentId) {
            try {
                return Optional.ofNullable((String) row(incidentId).get("stage"));
            } catch (Exception e) {
                return Optional.empty();
            }
        }

        Map<String, String> stages() throws Exception {
            Map<String, String> stages = new LinkedHashMap<>();
            for (Map<String, Object> row : panel()) {
                stages.put((String) row.get("incidentId"), (String) row.get("stage"));
            }
            return stages;
        }
    }

    /** A block of consecutive free ports, probed the way the Party Bus test probes its own. */
    static int freePortBlock(int size) throws IOException {
        for (int attempt = 0; attempt < 50; attempt++) {
            int base;
            try (ServerSocket socket = new ServerSocket(0, 50, java.net.InetAddress.getLoopbackAddress())) {
                base = socket.getLocalPort();
            }
            boolean free = true;
            for (int i = 0; i < size && free; i++) {
                try (ServerSocket probe = new ServerSocket(base + i)) {
                    probe.setReuseAddress(true);
                } catch (IOException e) {
                    free = false;
                }
            }
            if (free) {
                return base;
            }
        }
        throw new IOException("no free port block of " + size);
    }
}
