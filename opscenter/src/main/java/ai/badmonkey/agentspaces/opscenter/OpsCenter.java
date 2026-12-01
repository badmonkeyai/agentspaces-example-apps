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

import ai.badmonkey.agentspaces.api.space.Lease;
import ai.badmonkey.agentspaces.api.space.Space;
import ai.badmonkey.agentspaces.api.space.Template;
import ai.badmonkey.agentspaces.opscenter.agents.Assets;
import ai.badmonkey.agentspaces.opscenter.agents.Operations;
import ai.badmonkey.agentspaces.opscenter.agents.Remediation;
import ai.badmonkey.agentspaces.opscenter.agents.RiskPanel;
import ai.badmonkey.agentspaces.opscenter.agents.Triage;
import ai.badmonkey.agentspaces.opscenter.domain.Incidents.Diagnosis;
import ai.badmonkey.agentspaces.opscenter.domain.Incidents.Incident;
import ai.badmonkey.agentspaces.opscenter.domain.Incidents.IncidentRecord;
import ai.badmonkey.agentspaces.opscenter.domain.Incidents.OperatorApproval;
import ai.badmonkey.agentspaces.opscenter.domain.Incidents.RemediationDecision;
import ai.badmonkey.agentspaces.opscenter.domain.Incidents.RemediationProposal;
import ai.badmonkey.agentspaces.opscenter.domain.Incidents.RemediationReceipt;
import ai.badmonkey.agentspaces.opscenter.fleet.OpsFleet;
import ai.badmonkey.agentspaces.opscenter.fleet.OpsFleet.Peer;
import ai.badmonkey.agentspaces.opscenter.fleet.Watchtower;
import ai.badmonkey.agentspaces.opscenter.models.Models;

import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.function.Supplier;

import static ai.badmonkey.agentspaces.api.space.Matchers.eq;

/**
 * An autonomous operations center on AgentSpaces, Spring AI and (under {@code -Pembabel})
 * Embabel. Twelve peers in one JVM: a console, two triage workers, a staff peer, a risk
 * lead, three judges, three executors and a planner seat.
 *
 * <p>The scenario is the flagship from the pattern catalog. An incident appears.
 * Specialists discover and claim work. One agent crashes and its task reappears.
 * Independent judges disagree and a quorum resolves it. The operator sees the provenance
 * and authorizes the consequential action, but only one the quorum approved: a remediation
 * the quorum rejected is refused an approval and closes as rejected. An ordered worker
 * executes an approved one once. The final record carries the complete evidence chain.
 */
public final class OpsCenter {

    /**
     * How the demo runs. Headless by default, with a simulated officer approving, and with the
     * worker crash staged on the first incident.
     */
    public record Options(boolean simulatedOperator, Duration reviewTime, int basePort, int consolePort,
                          boolean stageCrash) {

        /** The twelve peers listen on {@code basePort} to {@code basePort + 11}. */
        public static final int DEFAULT_BASE_PORT = 7800;
        /** The console sits just past the peers' block, so the demo owns one range. */
        public static final int DEFAULT_CONSOLE_PORT = 7820;

        /**
         * From the environment: {@code OPSCENTER_OPERATOR=console} to approve from the console
         * yourself, and {@code OPSCENTER_BASE_PORT} / {@code OPSCENTER_CONSOLE_PORT} to move the
         * demo off ports another program holds.
         */
        public static Options fromEnvironment() {
            boolean console = "console".equalsIgnoreCase(System.getenv().getOrDefault("OPSCENTER_OPERATOR", "simulated"));
            return new Options(!console, Duration.ofSeconds(2), port("OPSCENTER_BASE_PORT", DEFAULT_BASE_PORT),
                    port("OPSCENTER_CONSOLE_PORT", DEFAULT_CONSOLE_PORT), true);
        }

        private static int port(String variable, int fallback) {
            String value = System.getenv(variable);
            if (value == null || value.isBlank()) {
                return fallback;
            }
            try {
                int port = Integer.parseInt(value.trim());
                if (port < 1 || port > 65_535) {
                    throw new IllegalArgumentException(variable + " must be a port between 1 and 65535, was " + value);
                }
                return port;
            } catch (NumberFormatException e) {
                throw new IllegalArgumentException(variable + " must be a port number, was '" + value + "'", e);
            }
        }

        /** The same options with no staged crash, for callers that only want the fleet. */
        public Options withoutCrash() {
            return new Options(simulatedOperator, reviewTime, basePort, consolePort, false);
        }
    }

    /** What boarding produced. Closing it closes every peer. */
    public record Seating(List<Peer> peers, Peer console, Peer planner, CrashSwitch crash,
                          Watchtower watchtower, int consolePort) implements AutoCloseable {

        /** The peer with this name. */
        public Peer peer(String name) {
            return peers.stream().filter(p -> p.name().equals(name)).findFirst()
                    .orElseThrow(() -> new IllegalArgumentException("no peer named " + name));
        }

        @Override
        public void close() {
            for (Peer peer : peers) {
                peer.close();
            }
        }
    }

    /**
     * Arranges the crash. Both triage workers share this hook. Whichever worker takes the
     * first incident becomes the victim: it stalls here, before the model is consulted, until
     * the demo closes its peer. Then the hook throws, so the take never completes, and the
     * lease lapses with nobody renewing it. Every other call, including the survivor's retry
     * of the same incident, passes straight through. If nobody kills the victim, the hook
     * gives up after a minute and the worker carries on.
     */
    public static final class CrashSwitch implements Triage.Hook {
        private final CountDownLatch armed = new CountDownLatch(1);
        private volatile boolean killed;
        private volatile String victim;

        @Override
        public void beforeThinking(String worker, Incident incident) {
            synchronized (this) {
                if (victim != null) {
                    return;
                }
                victim = worker;
            }
            armed.countDown();
            long deadline = System.nanoTime() + ceiling(60).toNanos();
            while (!killed && System.nanoTime() < deadline) {
                try {
                    Thread.sleep(50);
                } catch (InterruptedException e) {
                    // The binder interrupts its worker when the peer closes: that is the death.
                    Thread.currentThread().interrupt();
                    killed = true;
                }
            }
            if (killed) {
                throw new IllegalStateException(worker + " died mid-diagnosis");
            }
        }

        /** Waits until a worker is holding the first incident. */
        public boolean awaitTake(Duration timeout) throws InterruptedException {
            return armed.await(timeout.toMillis(), TimeUnit.MILLISECONDS);
        }

        /** The worker holding the first incident, once {@link #awaitTake} has returned true. */
        public String victim() {
            return victim;
        }

        public void kill() {
            killed = true;
        }
    }

    private OpsCenter() {
    }

    public static void main(String[] args) throws Exception {
        boolean watch = List.of(args).contains("--watch");
        Models models = Models.fromEnvironment();
        Options options = Options.fromEnvironment();
        Seating ops = board(models, options);
        try {
            say("models: " + models.name() + " · operator: " + (options.simulatedOperator() ? "simulated" : "console")
                    + " · console: http://localhost:" + ops.consolePort() + "/ (token " + Watchtower.OPERATOR_TOKEN + ")");
            Thread.sleep(2500);     // cards gossip through the group

            say("");
            say("== Incident 1: the disk fills on db-primary, and the first triage worker dies on the job ==");
            runIncident(ops, "INC-1", "db-primary", "disk usage alarm: data volume at 98 percent", "high", true);

            say("");
            say("== Incident 2: checkout latency, the routine path ==");
            runIncident(ops, "INC-2", "checkout-api", "p99 latency over 2 seconds since the 14:10 deploy", "medium", false);

            say("");
            Space evidence = ops.console().space(OpsFleet.EVIDENCE);
            for (String id : List.of("INC-1", "INC-2")) {
                say(id + ": " + readAll(evidence, RemediationReceipt.class, id).size() + " receipt(s), exactly one expected");
            }
            if (watch) {
                say("");
                say("--watch: the fleet stays up; browse the console at http://localhost:" + ops.consolePort() + "/");
                Thread.currentThread().join();
            }
        } finally {
            if (!watch) {
                ops.close();
            }
        }
    }

    /** Builds the fleet and binds every agent. Port 0 for the console picks a free one. */
    public static Seating board(Models models, Options options) throws Exception {
        int base = options.basePort();
        List<Peer> peers = new ArrayList<>();
        Peer console = seat(peers, "console", base, 0);
        Peer triageA = seat(peers, "triage-a", base + 1, base);
        Peer triageB = seat(peers, "triage-b", base + 2, base);
        Peer staff = seat(peers, "staff", base + 3, base);
        Peer riskLead = seat(peers, "risk-lead", base + 4, base);
        Peer judgeSecurity = seat(peers, "judge-security", base + 5, base);
        Peer judgeChange = seat(peers, "judge-change", base + 6, base);
        Peer judgeOps = seat(peers, "judge-ops", base + 7, base);
        Peer execA = seat(peers, "exec-a", base + 8, base);
        Peer execB = seat(peers, "exec-b", base + 9, base);
        Peer execC = seat(peers, "exec-c", base + 10, base);
        Peer planner = seat(peers, "planner", base + 11, base);

        CrashSwitch crash = new CrashSwitch();
        Triage.Hook hook = options.stageCrash() ? crash : Triage.Hook.NONE;
        triageA.bind(new Triage("triage-a", models.worker("triage"), hook));
        triageB.bind(new Triage("triage-b", models.worker("triage"), hook));

        staff.bind(new Assets("assets"));
        staff.bind(new Remediation("remediation", models.chat("remediation")));
        staff.bind(new Operations.Dispatcher());
        staff.bind(new Operations.Recorder());

        riskLead.bind(new RiskPanel.Lead());
        judgeSecurity.bind(new RiskPanel.Judge("judge-security", "security: trust boundaries and credentials",
                models.chat("judge-security")));
        judgeChange.bind(new RiskPanel.Judge("judge-change", "change control: reversibility and maintenance windows",
                models.chat("judge-change")));
        judgeOps.bind(new RiskPanel.Judge("judge-ops", "operations: customer impact and time to recover",
                models.chat("judge-ops")));

        for (OpsFleet.Seat seat : OpsFleet.formExecutionQuorum(List.of(execA, execB, execC))) {
            seat.peer().bind(new Operations.Executor(seat.raft(), seat.peer().name()));
        }

        console.bind(new Operations.WatchOfficer("watch-officer", options.simulatedOperator(), options.reviewTime()));
        Watchtower watchtower = console.run(Watchtower.over(console));
        int consolePort = watchtower.start(options.consolePort());

        return new Seating(List.copyOf(peers), console, planner, crash, watchtower, consolePort);
    }

    private static Peer seat(List<Peer> peers, String name, int port, int seedPort) throws Exception {
        Peer peer = OpsFleet.startPeer(name, port, seedPort);
        peers.add(peer);
        return peer;
    }

    /** Writes an incident onto the board from the given peer, signed by that peer. */
    public static Incident raise(Peer from, String id, String source, String summary, String severity) {
        Incident incident = new Incident(id, source, summary, severity);
        from.space(OpsFleet.INCIDENTS).write(incident, Lease.of(Duration.ofHours(12)));
        return incident;
    }

    private static void runIncident(Seating ops, String id, String source, String summary, String severity,
                                    boolean killFirstWorker) throws Exception {
        Space evidence = ops.console().space(OpsFleet.EVIDENCE);
        long start = System.nanoTime();
        raise(ops.console(), id, source, summary, severity);
        say(id + " written: " + summary);

        if (killFirstWorker) {
            if (ops.crash().awaitTake(ceiling(15))) {
                String victim = ops.crash().victim();
                say(victim + " took " + id + " and is consulting the model");
                ops.crash().kill();
                ops.peer(victim).close();
                say("kill -9 " + victim + ". Nothing renews its lease now; it lapses in 15 seconds.");
            } else {
                say("no worker took " + id + " within 15 seconds; both stay alive this run");
            }
        }

        Diagnosis diagnosis = await(() -> first(evidence, Diagnosis.class, id), ceiling(120))
                .orElseThrow(() -> new IllegalStateException("no diagnosis for " + id));
        say(elapsed(start) + " diagnosis by " + diagnosis.diagnosedBy() + ": " + diagnosis.cause());

        RemediationProposal proposal = await(() -> first(evidence, RemediationProposal.class, id), ceiling(60))
                .orElseThrow(() -> new IllegalStateException("no remediation proposal for " + id));
        say(elapsed(start) + " proposal: " + proposal.action() + " (reversible: " + proposal.reversible() + ")");

        RemediationDecision decision = await(() -> first(evidence, RemediationDecision.class, id), ceiling(60))
                .orElseThrow(() -> new IllegalStateException("no risk panel decision for " + id));
        say(elapsed(start) + " risk panel: " + decision.outcome() + " · tally " + decision.tally()
                + " · counted per " + decision.countedPer());

        if (!RiskPanel.APPROVE.equals(decision.outcome())) {
            // The panel binds the person: no approval is accepted and no order is placed. The recorder closes it.
            IncidentRecord rejected = await(() -> first(evidence, IncidentRecord.class, id), ceiling(60))
                    .orElseThrow(() -> new IllegalStateException("no closing record for rejected " + id));
            say(elapsed(start) + " closed as " + rejected.outcome() + ". Evidence chain:");
            rejected.evidence().forEach(line -> say("    " + line));
            return;
        }

        // A person may be approving from the console, so this wait is set for a person, not scaled.
        OperatorApproval approval = await(() -> first(evidence, OperatorApproval.class, id), Duration.ofSeconds(600))
                .orElseThrow(() -> new IllegalStateException("no operator approval for " + id));
        say(elapsed(start) + " approved by " + approval.operator() + ": " + approval.note());

        RemediationReceipt receipt = await(() -> first(evidence, RemediationReceipt.class, id), ceiling(90))
                .orElseThrow(() -> new IllegalStateException("no execution receipt for " + id));
        say(elapsed(start) + " executed once by " + receipt.executedBy() + " at log index " + receipt.commitIndex());

        IncidentRecord record = await(() -> first(evidence, IncidentRecord.class, id), ceiling(60))
                .orElseThrow(() -> new IllegalStateException("no closing record for " + id));
        say(elapsed(start) + " closed. Evidence chain:");
        record.evidence().forEach(line -> say("    " + line));
    }

    public static <T> Optional<T> first(Space space, Class<T> type, String incidentId) {
        return readAll(space, type, incidentId).stream().findFirst();
    }

    public static <T> List<T> readAll(Space space, Class<T> type, String incidentId) {
        return space.readAll(Template.of(type).where("incidentId", eq(incidentId)), 20);
    }

    /** How much the liveness ceilings stretch: {@code -Dopscenter.wait.scale=N}, default 3. */
    public static final int WAIT_SCALE = Integer.getInteger("opscenter.wait.scale", 3);

    /**
     * A liveness ceiling: the longest the demo (or the test) waits for an entry before giving up.
     * Each wait returns as soon as the entry appears, so a healthy run is as fast as ever. The
     * base values are what an idle laptop needs; the scale (default 3) covers a busy machine,
     * where a peer's frames can take 10 s or more to handle.
     */
    public static Duration ceiling(int seconds) {
        return Duration.ofSeconds((long) seconds * WAIT_SCALE);
    }

    public static <T> Optional<T> await(Supplier<Optional<T>> probe, Duration timeout) throws InterruptedException {
        long deadline = System.nanoTime() + timeout.toNanos();
        while (System.nanoTime() < deadline) {
            Optional<T> found = probe.get();
            if (found.isPresent()) {
                return found;
            }
            Thread.sleep(250);
        }
        return probe.get();
    }

    private static String elapsed(long start) {
        return String.format("[%5.1fs]", (System.nanoTime() - start) / 1_000_000_000.0);
    }

    private static void say(String line) {
        System.out.println(line);
    }
}
