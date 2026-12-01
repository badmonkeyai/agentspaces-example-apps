package ai.badmonkey.agentspaces.superfriends.planner.embabel;

import static ai.badmonkey.agentspaces.api.space.Matchers.eq;
import static org.assertj.core.api.Assertions.assertThat;

import ai.badmonkey.agentspaces.agent.annotation.AgentSpec;
import ai.badmonkey.agentspaces.agent.annotation.BidFunction;
import ai.badmonkey.agentspaces.agent.annotation.Ballot;
import ai.badmonkey.agentspaces.agent.annotation.SpaceTake;
import ai.badmonkey.agentspaces.agent.capability.VoteClient;
import ai.badmonkey.agentspaces.api.space.Lease;
import ai.badmonkey.agentspaces.api.space.Space;
import ai.badmonkey.agentspaces.api.space.Template;
import ai.badmonkey.agentspaces.capabilities.vote.VoteCapability;
import ai.badmonkey.agentspaces.runtime.FleetRuntime;
import ai.badmonkey.agentspaces.runtime.PropertiesLoader;
import ai.badmonkey.agentspaces.superfriends.common.Await;
import ai.badmonkey.agentspaces.superfriends.common.Cards;
import ai.badmonkey.agentspaces.superfriends.common.Tags;
import ai.badmonkey.agentspaces.superfriends.planner.embabel.HallPlanner.Question;
import ai.badmonkey.agentspaces.superfriends.planner.embabel.HallPlanner.Verdict;
import ai.badmonkey.agentspaces.superfriends.wire.Approval;
import ai.badmonkey.agentspaces.superfriends.wire.ChartRequest;
import ai.badmonkey.agentspaces.superfriends.wire.DeckRequest;
import ai.badmonkey.agentspaces.superfriends.wire.Dossier;
import ai.badmonkey.agentspaces.superfriends.wire.EntityLookupRequest;
import ai.badmonkey.agentspaces.superfriends.wire.EvidenceExpected;
import ai.badmonkey.agentspaces.superfriends.wire.EvidenceJoined;
import ai.badmonkey.agentspaces.superfriends.wire.Finding;
import ai.badmonkey.agentspaces.superfriends.wire.Hall;
import ai.badmonkey.agentspaces.superfriends.wire.Inquiry;
import ai.badmonkey.agentspaces.superfriends.wire.InquiryClosed;
import ai.badmonkey.agentspaces.superfriends.wire.Ref;
import ai.badmonkey.agentspaces.superfriends.wire.ReportRequest;
import ai.badmonkey.agentspaces.superfriends.wire.ServiceDone;
import ai.badmonkey.agentspaces.superfriends.wire.Source;
import ai.badmonkey.agentspaces.superfriends.wire.TradeOrder;
import ai.badmonkey.agentspaces.superfriends.wire.XSearchRequest;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;
import org.springframework.context.ConfigurableApplicationContext;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.net.ServerSocket;
import java.time.Duration;
import java.time.Instant;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Level 0, one JVM, under {@code -Pembabel}: the Embabel seat beside three observer peers that play
 * the rest of the fleet (two fake gather services, three buying analysts and a fake report service
 * completing a {@link Dossier} into {@code reports}). GOAP must plan the inquiry's spine through the
 * fleet's report action and reach a {@link Verdict}; every other assertion reads a space.
 */
class EmbabelPlannerFlowTest {

    static final Lease MONTH = Lease.of(Duration.ofDays(30));

    static int freePort() {
        try (ServerSocket socket = new ServerSocket(0, 50, java.net.InetAddress.getLoopbackAddress())) {
            return socket.getLocalPort();
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    /** An observer peer: the twelve spaces, seeded from the planner. */
    static Map<String, Object> observer(int port, int seedPort) {
        Map<String, Object> p = new HashMap<>();
        p.put("agentspaces.bind", "127.0.0.1:" + port);
        p.put("agentspaces.tick-millis", "250");
        p.put("agentspaces.security.profile", "dev-local");
        p.put("agentspaces.groups[0].name", Hall.GROUP);
        p.put("agentspaces.groups[0].founding", Hall.FOUNDING);
        p.put("agentspaces.groups[0].seeds[0]", "127.0.0.1:" + seedPort);
        for (int i = 0; i < Hall.SPACES.size(); i++) {
            p.put("agentspaces.groups[0].spaces[" + i + "].name", Hall.SPACES.get(i));
            p.put("agentspaces.groups[0].spaces[" + i + "].settle-window-millis", "200");
            if (Hall.TASKS.equals(Hall.SPACES.get(i))) {
                p.put("agentspaces.groups[0].spaces[" + i + "].strategy", "AUCTION");
                p.put("agentspaces.groups[0].spaces[" + i + "].settle-window-millis", "1000");
            }
        }
        return p;
    }

    /** The seat's overrides as command-line arguments (they outrank application.yaml). */
    static String[] planner(int port) {
        return new String[] {
                "--agentspaces.bind=127.0.0.1:" + port,
                "--agentspaces.console.port=0",
                "--agentspaces.embabel.deploy-poll-millis=250",
                "--superfriends.desk.timeout=2s",
                "--superfriends.chair.fill-wait=2s",
                "--superfriends.chair.card-wait=20s",
                "--superfriends.embabel.decision-timeout=120s",
                "--superfriends.embabel.action-timeout=60s",
                "--superfriends.embabel.card-wait=60s"};
    }

    static Space space(FleetRuntime peer, String name) {
        return peer.context().group().space(name);
    }

    @AgentSpec(name = "x-search", description = "fake x-search")
    public static final class FakeXSearch {

        @BidFunction(space = Hall.TASKS)
        public double bid(Object request) {
            return 1.0;
        }
        private final Space knowledge;

        FakeXSearch(Space knowledge) {
            this.knowledge = knowledge;
        }

        @SpaceTake(space = Hall.TASKS, lease = "5m", pollTimeout = "300ms", resultSpace = Hall.KNOWLEDGE,
                resultLease = "30d")
        public ServiceDone search(XSearchRequest request) {
            for (int i = 1; i <= 2; i++) {
                knowledge.write(new Finding(request.inquiryId(), "x-search", request.ticker(), "post",
                        "post " + i + " about " + request.ticker(), List.of(Ref.ticker(request.ticker())),
                        List.of(Source.url("https://x.example/" + i, "post " + i)), 0.6, Instant.now()), MONTH,
                        Tags.of(request.inquiryId(), request.ticker(), "x-search"));
            }
            return new ServiceDone(request.inquiryId(), request.ticker(), "x-search", 2, Instant.now());
        }
    }

    @AgentSpec(name = "entity-lookup", description = "fake entity-lookup")
    public static final class FakeEntityLookup {
        private final Space knowledge;

        FakeEntityLookup(Space knowledge) {
            this.knowledge = knowledge;
        }

        @SpaceTake(space = Hall.TASKS, lease = "5m", pollTimeout = "300ms", resultSpace = Hall.KNOWLEDGE,
                resultLease = "30d")
        public ServiceDone lookup(EntityLookupRequest request) {
            knowledge.write(new Finding(request.inquiryId(), "entity-lookup", request.ticker(), "entity",
                    request.ticker() + " is a company", List.of(Ref.ticker(request.ticker())),
                    List.of(Source.url("https://registry.example/" + request.ticker(), "registry")), 0.9,
                    Instant.now()), MONTH, Tags.of(request.inquiryId(), request.ticker(), "entity-lookup"));
            return new ServiceDone(request.inquiryId(), request.ticker(), "entity-lookup", 1, Instant.now());
        }
    }

    /** The fake report service: Claude's seat in this test; the dossier is the take's result into reports. */
    @AgentSpec(name = "report", description = "fake report", goals = {"write the dossier"})
    public static final class FakeReport {

        @BidFunction(space = Hall.TASKS)
        public double bid(Object request) {
            return 1.0;
        }
        @SpaceTake(space = Hall.TASKS, lease = "5m", pollTimeout = "300ms", resultSpace = Hall.REPORTS,
                resultLease = "30d")
        public Dossier report(ReportRequest request) {
            return new Dossier(request.inquiryId(), request.ticker(),
                    "# " + request.ticker() + " dossier\n\n## Summary\n\nA fake dossier for " + request.inquiryId()
                            + ".\n", List.of(), "test-report", Instant.now());
        }
    }

    @AgentSpec(name = "analyst", description = "fake analyst")
    public static final class Analyst {
        @Ballot(space = Hall.VOTES, prefix = Hall.POSITION_PREFIX, lease = "30m")
        public String vote(VoteCapability.Proposal proposal) {
            return Hall.BUY;
        }
    }

    static <T> List<T> all(Space space, Class<T> type, String inquiryId) {
        return space.readAll(Template.of(type).where("inquiryId", eq(inquiryId)), 100);
    }

    @Test
    @Timeout(300)
    void goapPlansTheInquiryThroughTheFleetsReportActionToAVerdict() throws Exception {
        int plannerPort = freePort();
        try (ConfigurableApplicationContext planner = EmbabelPlannerApp.run(planner(plannerPort));
             FleetRuntime o1 = FleetRuntime.start(PropertiesLoader.flat(observer(freePort(), plannerPort)));
             FleetRuntime o2 = FleetRuntime.start(PropertiesLoader.flat(observer(freePort(), plannerPort)));
             FleetRuntime o3 = FleetRuntime.start(PropertiesLoader.flat(observer(freePort(), plannerPort)))) {
            assertThat(planner.isRunning()).isTrue();
            o1.bind(new FakeXSearch(space(o1, Hall.KNOWLEDGE)));
            o1.bind(new FakeEntityLookup(space(o1, Hall.KNOWLEDGE)));
            o1.bind(new Analyst());
            o2.bind(new Analyst());
            o3.bind(new Analyst());
            o3.bind(new FakeReport());

            var discovery = o2.context().group().discovery();
            assertThat(Await.until(Duration.ofSeconds(60), () -> Cards.anyConsumer(discovery, XSearchRequest.class)
                    && Cards.anyConsumer(discovery, EntityLookupRequest.class)
                    && Cards.anyConsumer(discovery, ReportRequest.class)
                    && Cards.consumers(discovery, VoteCapability.Proposal.class).size() >= 3))
                    .as("service, report and analyst cards reach the fleet").isTrue();

            // The generated fleet agent must carry the report action before the plan is made.
            HallSeat seat = planner.getBean(HallSeat.class);
            assertThat(seat.awaitFleet()).as("report action deployed on the platform").isTrue();
            Thread.sleep(1500);

            Space inquiries = space(o2, Hall.INQUIRIES);
            Space knowledge = space(o2, Hall.KNOWLEDGE);
            Space tasks = space(o2, Hall.TASKS);
            Space orders = space(o2, Hall.ORDERS);
            Space reports = space(o2, Hall.REPORTS);

            Verdict verdict = seat.ask(new Question("ACME", "Should we hold into earnings?"));
            String id = verdict.inquiryId();
            assertThat(id).startsWith("INQ-");
            assertThat(verdict.ticker()).isEqualTo("ACME");
            assertThat(verdict.position()).isEqualTo(Hall.BUY);
            assertThat(verdict.summary()).isNotBlank();

            // The plan GOAP made: the local spine with the fleet's report action in the middle.
            assertThat(seat.plans()).isNotEmpty();
            String plan = seat.plans().get(0);
            assertThat(plan).contains("open").contains("awaitDecision").contains("commission")
                    .contains(HallBridge.REPORT_ACTION).contains("brief");
            assertThat(plan.indexOf("commission")).isLessThan(plan.indexOf(HallBridge.REPORT_ACTION));
            assertThat(plan.indexOf(HallBridge.REPORT_ACTION)).isLessThan(plan.indexOf("brief"));

            // The hall ran as it does without Embabel: the chair's expectation, the join, the decision, the order.
            assertThat(all(inquiries, Inquiry.class, id)).singleElement()
                    .satisfies(i -> assertThat(i.openedBy()).isEqualTo("embabel"));
            assertThat(all(knowledge, EvidenceExpected.class, id)).singleElement().satisfies(e -> {
                assertThat(e.services()).isEqualTo(2);
                assertThat(e.serviceNames()).containsExactlyInAnyOrder("x-search", "entity-lookup");
            });
            assertThat(all(inquiries, EvidenceJoined.class, id)).singleElement()
                    .satisfies(j -> assertThat(j.findings()).isEqualTo(3));
            VoteCapability.Decision decision = planner.getBean(VoteClient.class).decision(Hall.positionProposal(id))
                    .orElseThrow();
            assertThat(decision.winner()).isEqualTo(Hall.BUY);
            assertThat(all(orders, Approval.class, id)).singleElement()
                    .satisfies(a -> assertThat(a.approvedBy()).isEqualTo("simulated-operator"));
            assertThat(Await.until(Duration.ofSeconds(30), () -> !all(orders, TradeOrder.class, id).isEmpty()))
                    .as("TradeOrder for " + id).isTrue();

            // The plan, not the decision desk, commissioned the dossier: exactly one, and no chart or deck request.
            assertThat(all(reports, Dossier.class, id)).singleElement()
                    .satisfies(d -> assertThat(d.author()).isEqualTo("test-report"));
            assertThat(all(tasks, ChartRequest.class, id)).isEmpty();
            assertThat(all(tasks, DeckRequest.class, id)).isEmpty();
            assertThat(Await.until(Duration.ofSeconds(30), () -> !all(reports, InquiryClosed.class, id).isEmpty()))
                    .as("InquiryClosed for " + id).isTrue();
            assertThat(all(reports, InquiryClosed.class, id).get(0).outcome()).isEqualTo("decided");
        }
    }
}
