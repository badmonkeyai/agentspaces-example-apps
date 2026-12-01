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

import ai.badmonkey.agentspaces.api.space.Lease;
import ai.badmonkey.agentspaces.api.space.Space;
import ai.badmonkey.agentspaces.api.space.SpaceEvent;
import ai.badmonkey.agentspaces.api.space.Subscription;
import ai.badmonkey.agentspaces.api.space.Template;
import ai.badmonkey.agentspaces.console.CommandContext;
import ai.badmonkey.agentspaces.console.ConsoleCommand;
import ai.badmonkey.agentspaces.console.ConsolePanel;
import ai.badmonkey.agentspaces.console.ConsoleView;
import ai.badmonkey.agentspaces.console.FleetCommander;
import ai.badmonkey.agentspaces.console.FleetConsoleServer;
import ai.badmonkey.agentspaces.opscenter.agents.Remediation;
import ai.badmonkey.agentspaces.opscenter.agents.RiskPanel;
import ai.badmonkey.agentspaces.opscenter.domain.Incidents.Diagnosis;
import ai.badmonkey.agentspaces.opscenter.domain.Incidents.Incident;
import ai.badmonkey.agentspaces.opscenter.domain.Incidents.IncidentRecord;
import ai.badmonkey.agentspaces.opscenter.domain.Incidents.OperatorApproval;
import ai.badmonkey.agentspaces.opscenter.domain.Incidents.RemediationDecision;
import ai.badmonkey.agentspaces.opscenter.domain.Incidents.RemediationOrder;
import ai.badmonkey.agentspaces.opscenter.domain.Incidents.RemediationProposal;
import ai.badmonkey.agentspaces.opscenter.domain.Incidents.RemediationReceipt;

import java.io.IOException;
import java.time.Duration;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

import static ai.badmonkey.agentspaces.api.space.Matchers.eq;

/**
 * The operator's seat: the fleet console served from the console peer. It shows the
 * incidents, the orders and the results, an Incidents panel with the stage each incident has
 * reached, and two commands. "Raise incident" writes an incident the way a monitor would.
 * "Approve remediation" is the human gate: the console peer writes a signed
 * {@code OperatorApproval}, with the authenticated operator as attribution (the single static
 * token audits as {@code operator}) and an entry in the audit space, and the dispatcher reacts
 * to it. The gate sits behind the risk panel: the command refuses an incident the panel
 * rejected, or has not decided, and says why.
 *
 * <p>The console also offers a "Broadcast directive" form (PAUSE, RESUME, DRAIN) whenever
 * command-and-control is on. It writes a {@code Directive} into {@link OpsFleet#CONTROL}, which
 * is the one thing that space is for here; no agent in this app attaches a directive gate.
 */
public final class Watchtower implements AutoCloseable {

    public static final String OPERATOR_TOKEN = "opscenter-operator";
    public static final List<String> SOURCES = List.of("db-primary", "checkout-api", "auth-gateway", "payments-vault");
    public static final List<String> SEVERITIES = List.of("low", "medium", "high", "critical");

    private final ConsoleView view;
    private final FleetConsoleServer server;
    private final Roster roster;

    private Watchtower(ConsoleView view, FleetConsoleServer server, Roster roster) {
        this.view = view;
        this.server = server;
        this.roster = roster;
    }

    public static Watchtower over(OpsFleet.Peer peer) {
        ConsoleView view = ConsoleView.builder()
                .space(OpsFleet.INCIDENTS, peer.space(OpsFleet.INCIDENTS), Incident.class)
                .space(OpsFleet.ACTIONS, peer.space(OpsFleet.ACTIONS), RemediationOrder.class)
                .space(OpsFleet.EVIDENCE, peer.space(OpsFleet.EVIDENCE))
                .results(OpsFleet.EVIDENCE, Diagnosis.class, d -> ((Diagnosis) d).diagnosedBy())
                .results(OpsFleet.EVIDENCE, RemediationProposal.class, p -> ((RemediationProposal) p).proposedBy())
                .results(OpsFleet.EVIDENCE, RemediationReceipt.class, r -> ((RemediationReceipt) r).executedBy())
                .results(OpsFleet.EVIDENCE, IncidentRecord.class, r -> "recorder")
                .members(() -> peer.runtime().membership().allMembers())
                .discovery(peer.discovery())
                .build();
        FleetCommander commander = FleetCommander.builder(peer.spaces()::get)
                .controlSpace(OpsFleet.CONTROL)
                .auditSpace(OpsFleet.AUDIT)
                .view(view)
                .command(raiseIncident())
                .command(approveRemediation(peer.space(OpsFleet.EVIDENCE)))
                .build();
        Roster roster = new Roster(peer.space(OpsFleet.INCIDENTS));
        FleetConsoleServer server = FleetConsoleServer.builder(view)
                .fleetName(OpsFleet.GROUP)
                .commandAndControl(commander, OPERATOR_TOKEN)
                .panel(incidentsPanel(peer, roster))
                .build();
        return new Watchtower(view, server, roster);
    }

    /** Starts serving; {@code 0} picks a free port. Returns the bound port. */
    public int start(int port) throws IOException {
        return server.start(port);
    }

    @Override
    public void close() {
        server.close();
        roster.close();
        view.close();
    }

    private static ConsoleCommand raiseIncident() {
        return new ConsoleCommand() {
            @Override
            public String id() {
                return "raise-incident";
            }

            @Override
            public String title() {
                return "Raise incident";
            }

            @Override
            public String description() {
                return "Writes an incident onto the board, the way a monitor would.";
            }

            @Override
            public List<Field> fields() {
                return List.of(Field.text("incidentId", "Incident id"),
                        Field.select("source", "Source", SOURCES),
                        Field.text("summary", "Summary"),
                        Field.select("severity", "Severity", SEVERITIES));
            }

            @Override
            public Outcome execute(Map<String, String> args, CommandContext ctx) {
                String id = args.getOrDefault("incidentId", "").trim();
                if (id.isEmpty()) {
                    return Outcome.failed("an incident needs an id");
                }
                Incident incident = new Incident(id, args.getOrDefault("source", SOURCES.get(0)),
                        args.getOrDefault("summary", "raised from the console"),
                        args.getOrDefault("severity", "medium"));
                String entryId = ctx.dispatch(OpsFleet.INCIDENTS, incident, Duration.ofHours(12));
                ctx.audit("raise-incident", id + " from " + incident.source());
                return Outcome.dispatched("raised " + id, entryId);
            }
        };
    }

    private static ConsoleCommand approveRemediation(Space evidence) {
        return new ConsoleCommand() {
            @Override
            public String id() {
                return "approve-remediation";
            }

            @Override
            public String title() {
                return "Approve remediation";
            }

            @Override
            public String description() {
                return "The human gate. Approves a remediation the risk panel approved; the dispatcher then "
                        + "places the order on the ordered actions space. An incident the panel rejected, "
                        + "or has not decided, is refused.";
            }

            @Override
            public List<Field> fields() {
                return List.of(Field.text("incidentId", "Incident id"), Field.text("note", "Note"));
            }

            @Override
            public Outcome execute(Map<String, String> args, CommandContext ctx) {
                String id = args.getOrDefault("incidentId", "").trim();
                if (id.isEmpty()) {
                    return Outcome.failed("name the incident to approve");
                }
                Optional<String> refusal = RiskPanel.refusal(evidence, id, Duration.ZERO);
                if (refusal.isPresent()) {
                    ctx.audit("approve-remediation refused", id + ": " + refusal.get());
                    return Outcome.failed("approval refused: " + refusal.get());
                }
                OperatorApproval approval = new OperatorApproval(id, Remediation.proposalId(id), ctx.operator(),
                        args.getOrDefault("note", "approved from the console"));
                String entryId = ctx.dispatch(OpsFleet.EVIDENCE, approval, Duration.ofHours(12));
                ctx.audit("approve-remediation", id + " by " + ctx.operator());
                return Outcome.dispatched("approved " + id, entryId);
            }
        };
    }

    /**
     * What the console peer has seen written to the incidents space. A triage worker takes an
     * incident, and a completed take removes the entry, so the space alone shows an incident
     * only until the first worker claims it. The roster keeps each one for the panel, which
     * then reads the stage from the evidence space.
     */
    private static final class Roster implements AutoCloseable {

        private static final int CAPACITY = 500;

        private final Space incidents;
        private final Map<String, Incident> seen = Collections.synchronizedMap(new LinkedHashMap<>() {
            @Override
            protected boolean removeEldestEntry(Map.Entry<String, Incident> eldest) {
                return size() > CAPACITY;
            }
        });
        private final Subscription subscription;

        Roster(Space incidents) {
            this.incidents = incidents;
            this.subscription = incidents.notify(Template.of(Incident.class), event -> {
                if (event.kind() == SpaceEvent.Kind.WRITTEN) {
                    seen.putIfAbsent(event.entry().incidentId(), event.entry());
                }
            }, Lease.of(Duration.ofDays(365)));
        }

        /** Every incident this console has seen, oldest first, including any still unclaimed on the board. */
        List<Incident> all() {
            for (Incident incident : incidents.readAll(Template.of(Incident.class), 50)) {
                seen.putIfAbsent(incident.incidentId(), incident);
            }
            synchronized (seen) {
                return List.copyOf(seen.values());
            }
        }

        @Override
        public void close() {
            subscription.close();
        }
    }

    /** One row per incident: where it stands, from what the evidence space holds. */
    private static ConsolePanel incidentsPanel(OpsFleet.Peer peer, Roster roster) {
        return new ConsolePanel() {
            @Override
            public String id() {
                return "incidents";
            }

            @Override
            public String title() {
                return "Incidents";
            }

            @Override
            public Object data() {
                Space evidence = peer.space(OpsFleet.EVIDENCE);
                List<Map<String, Object>> rows = new ArrayList<>();
                Set<String> listed = new LinkedHashSet<>();
                for (Incident incident : roster.all()) {
                    listed.add(incident.incidentId());
                    rows.add(row(evidence, incident.incidentId(), incident.source(), incident.severity()));
                }
                // A record whose incident this console never saw written still shows, with what the record knows.
                for (IncidentRecord record : evidence.readAll(Template.of(IncidentRecord.class), 50)) {
                    if (listed.add(record.incidentId())) {
                        rows.add(row(evidence, record.incidentId(), "", ""));
                    }
                }
                return rows;
            }
        };
    }

    private static Map<String, Object> row(Space evidence, String id, String source, String severity) {
        Map<String, Object> row = new LinkedHashMap<>();
        row.put("incidentId", id);
        row.put("source", source);
        row.put("severity", severity);
        row.put("stage", stage(evidence, id));
        return row;
    }

    /** The furthest stage the evidence space shows for the incident, from the end of the lifecycle backwards. */
    private static String stage(Space evidence, String id) {
        Optional<IncidentRecord> record = find(evidence, IncidentRecord.class, id);
        if (record.isPresent()) {
            return "closed: " + record.get().outcome();
        }
        if (find(evidence, RemediationReceipt.class, id).isPresent()) {
            return "executed";
        }
        if (find(evidence, OperatorApproval.class, id).isPresent()) {
            return "approved";
        }
        Optional<RemediationDecision> decision = find(evidence, RemediationDecision.class, id);
        if (decision.isPresent()) {
            return "decided: " + decision.get().outcome() + " (" + decision.get().tally() + ")";
        }
        if (find(evidence, RemediationProposal.class, id).isPresent()) {
            return "under review";
        }
        if (find(evidence, Diagnosis.class, id).isPresent()) {
            return "diagnosed";
        }
        return "open";
    }

    private static <T> Optional<T> find(Space space, Class<T> type, String incidentId) {
        return space.readAll(Template.of(type).where("incidentId", eq(incidentId)), 1).stream().findFirst();
    }
}
