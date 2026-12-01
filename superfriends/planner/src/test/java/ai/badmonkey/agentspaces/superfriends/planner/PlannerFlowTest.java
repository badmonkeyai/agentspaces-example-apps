package ai.badmonkey.agentspaces.superfriends.planner;

import static ai.badmonkey.agentspaces.api.space.Matchers.eq;
import static org.assertj.core.api.Assertions.assertThat;

import ai.badmonkey.agentspaces.agent.annotation.AgentSpec;
import ai.badmonkey.agentspaces.agent.annotation.BidFunction;
import ai.badmonkey.agentspaces.agent.annotation.Ballot;
import ai.badmonkey.agentspaces.agent.annotation.SpaceTake;
import ai.badmonkey.agentspaces.agent.reduce.Reductions;
import ai.badmonkey.agentspaces.api.ad.AssetCard;
import ai.badmonkey.agentspaces.api.space.Lease;
import ai.badmonkey.agentspaces.api.space.Space;
import ai.badmonkey.agentspaces.api.space.Template;
import ai.badmonkey.agentspaces.capabilities.vote.VoteCapability;
import ai.badmonkey.agentspaces.common.id.GroupId;
import ai.badmonkey.agentspaces.common.id.PeerId;
import ai.badmonkey.agentspaces.connect.AssetProvider;
import ai.badmonkey.agentspaces.connect.ConnectorRuntime;
import ai.badmonkey.agentspaces.runtime.FleetRuntime;
import ai.badmonkey.agentspaces.runtime.PropertiesLoader;
import ai.badmonkey.agentspaces.superfriends.common.Await;
import ai.badmonkey.agentspaces.superfriends.common.Cards;
import ai.badmonkey.agentspaces.superfriends.common.Scripted;
import ai.badmonkey.agentspaces.superfriends.common.Tags;
import ai.badmonkey.agentspaces.superfriends.wire.Approval;
import ai.badmonkey.agentspaces.superfriends.wire.DeckRequest;
import ai.badmonkey.agentspaces.superfriends.wire.Dossier;
import ai.badmonkey.agentspaces.superfriends.wire.EntityLookupRequest;
import ai.badmonkey.agentspaces.superfriends.wire.EvidenceExpected;
import ai.badmonkey.agentspaces.superfriends.wire.EvidenceJoined;
import ai.badmonkey.agentspaces.superfriends.wire.Fill;
import ai.badmonkey.agentspaces.superfriends.wire.Finding;
import ai.badmonkey.agentspaces.superfriends.wire.Hall;
import ai.badmonkey.agentspaces.superfriends.wire.Inquiry;
import ai.badmonkey.agentspaces.superfriends.wire.InquiryClosed;
import ai.badmonkey.agentspaces.superfriends.wire.PositionBook;
import ai.badmonkey.agentspaces.superfriends.wire.Ref;
import ai.badmonkey.agentspaces.superfriends.wire.ServiceDone;
import ai.badmonkey.agentspaces.superfriends.wire.Services;
import ai.badmonkey.agentspaces.superfriends.wire.Source;
import ai.badmonkey.agentspaces.superfriends.wire.TradeOrder;
import ai.badmonkey.agentspaces.superfriends.wire.XSearchRequest;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.boot.builder.SpringApplicationBuilder;
import org.springframework.context.ConfigurableApplicationContext;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.net.ServerSocket;
import java.time.Duration;
import java.time.Instant;
import java.time.InstantSource;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Level 0, one JVM: the planner application beside three observer peers that play the rest of the
 * fleet (two fake gather services, three ballots, a fake graph asset, a fake desk and a fake report
 * service). Every assertion reads a space.
 */
class PlannerFlowTest {

    static final Lease HOUR = Lease.of(Duration.ofHours(1));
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

    /**
     * The planner's overrides as command-line arguments: those outrank application.yaml, where
     * {@code SpringApplicationBuilder.properties(...)} (default properties) would rank below it.
     */
    static String[] planner(int port) {
        return new String[] {
                "--agentspaces.bind=127.0.0.1:" + port,
                "--agentspaces.console.port=0",
                "--superfriends.desk.timeout=2s",
                "--superfriends.chair.fill-wait=2s",
                "--superfriends.chair.card-wait=20s"};
    }

    static Space space(FleetRuntime peer, String name) {
        return peer.context().group().space(name);
    }

    /** A fake x-search: two findings, one ServiceDone. */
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

    /** A fake entity-lookup: one finding, one ServiceDone. */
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

    /** A ballot agent that always buys; one per observer peer, so three peers make the quorum. */
    @AgentSpec(name = "analyst", description = "fake analyst")
    public static final class Analyst {
        @Ballot(space = Hall.VOTES, prefix = Hall.POSITION_PREFIX, lease = "30m")
        public String vote(VoteCapability.Proposal proposal) {
            return Hall.BUY;
        }
    }

    /** A fake graph asset whose coverage answer says entity-lookup is fresh. */
    static final class FakeGraph implements AssetProvider {
        @Override
        public List<AssetCard> describeAssets(GroupId group, PeerId issuer, Instant now) {
            return List.of(new AssetCard("aspace://" + group.value() + "/asset/" + Hall.ASSET_GRAPH, issuer, group, now,
                    Duration.ofMinutes(15), Hall.ASSET_GRAPH, "datascript://test", "fake graph", "rows", "PT5M",
                    Map.of(), Map.of()));
        }

        @Override
        public QueryResult query(String asset, Map<String, String> parameters) {
            if ("coverage".equals(parameters.get("q"))) {
                return QueryResult.of(List.of(Map.of("service", "entity-lookup", "findings", "1",
                        "newest", Instant.now().toString(), "oldest", Instant.now().toString())));
            }
            return QueryResult.of(List.of());
        }
    }

    static <T> List<T> all(Space space, Class<T> type, String inquiryId) {
        return space.readAll(Template.of(type).where("inquiryId", eq(inquiryId)), 100);
    }

    @Test
    @Timeout(240)
    void theChairRunsAnInquiryFromEvidenceToTheLedgerAndRecallSkipsFreshServices() throws Exception {
        int plannerPort = freePort();
        try (ConfigurableApplicationContext planner = new SpringApplicationBuilder(PlannerApp.class)
                     .run(planner(plannerPort));
             FleetRuntime o1 = FleetRuntime.start(PropertiesLoader.flat(observer(freePort(), plannerPort)));
             FleetRuntime o2 = FleetRuntime.start(PropertiesLoader.flat(observer(freePort(), plannerPort)));
             FleetRuntime o3 = FleetRuntime.start(PropertiesLoader.flat(observer(freePort(), plannerPort)))) {
            assertThat(planner.isRunning()).isTrue();
            // ChatClient.Builder is backed by this peer's own ChatModel (the fleet's is a fallback):
            // the scripted answer to a plan marker proves it, with no model server on the fleet.
            String planned = planner.getBean(ChatClient.Builder.class).build().prompt()
                    .user(Scripted.marker("plan", "ACME") + "plan the inquiry").call().content();
            assertThat(planned).contains("x-search");
            o1.bind(new FakeXSearch(space(o1, Hall.KNOWLEDGE)));
            o1.bind(new FakeEntityLookup(space(o1, Hall.KNOWLEDGE)));
            o1.bind(new Analyst());
            o2.bind(new Analyst());
            o3.bind(new Analyst());

            // The cast is visible on a peer other than the one that bound it before the inquiry opens.
            var discovery = o3.context().group().discovery();
            assertThat(Await.until(Duration.ofSeconds(60), () -> Cards.anyConsumer(discovery, XSearchRequest.class)
                    && Cards.anyConsumer(discovery, EntityLookupRequest.class)
                    && Cards.consumers(discovery, VoteCapability.Proposal.class).size() >= 3))
                    .as("service and analyst cards reach the fleet").isTrue();
            Thread.sleep(1500);

            Space inquiries = space(o2, Hall.INQUIRIES);
            Space knowledge = space(o2, Hall.KNOWLEDGE);
            Space tasks = space(o2, Hall.TASKS);
            Space votes = space(o2, Hall.VOTES);
            Space orders = space(o2, Hall.ORDERS);
            Space reports = space(o2, Hall.REPORTS);

            // 1. The chair asks exactly the two services with cards.
            inquiries.write(new Inquiry("INQ-T1", "ACME", "What is the street saying about ACME?", 360, "", "test",
                    Instant.now()), HOUR, Tags.of("INQ-T1", "ACME", "test"));
            assertThat(Await.until(Duration.ofSeconds(60), () -> all(knowledge, EvidenceExpected.class, "INQ-T1").size() == 1))
                    .as("EvidenceExpected for INQ-T1").isTrue();
            EvidenceExpected expected = all(knowledge, EvidenceExpected.class, "INQ-T1").get(0);
            assertThat(expected.services()).isEqualTo(2);
            assertThat(expected.serviceNames()).containsExactlyInAnyOrder("x-search", "entity-lookup");
            for (Services.Spec spec : Services.gather()) {
                if (!expected.serviceNames().contains(spec.name())) {
                    assertThat(all(tasks, spec.requestType(), "INQ-T1")).as("no request for " + spec.name()).isEmpty();
                }
            }

            // 2. The join fires once with both completions.
            assertThat(Await.until(Duration.ofSeconds(60), () -> all(inquiries, EvidenceJoined.class, "INQ-T1").size() == 1))
                    .as("EvidenceJoined for INQ-T1").isTrue();
            EvidenceJoined joined = all(inquiries, EvidenceJoined.class, "INQ-T1").get(0);
            assertThat(joined.findings()).isEqualTo(3);
            assertThat(joined.services()).containsExactly("entity-lookup", "x-search");
            assertThat(joined.sentimentSettled()).isFalse();

            // 3. The motion, three ballots, the decision.
            String proposalId = Hall.positionProposal("INQ-T1");
            assertThat(Await.until(Duration.ofSeconds(30), () -> !votes.readAll(
                    Template.of(VoteCapability.Proposal.class).where("proposalId", eq(proposalId)), 10).isEmpty()))
                    .as("proposal " + proposalId).isTrue();
            VoteCapability.Proposal proposal = votes.read(Template.of(VoteCapability.Proposal.class)
                    .where("proposalId", eq(proposalId))).orElseThrow();
            assertThat(proposal.question()).contains("ticker=ACME").contains("inquiry=INQ-T1").contains("findings=3");
            assertThat(proposal.options()).containsExactly(Hall.BUY, Hall.SELL, Hall.HOLD);
            assertThat(proposal.quorum()).isEqualTo(3);
            assertThat(Await.until(Duration.ofSeconds(60), () -> votes.readAll(
                    Template.of(VoteCapability.Ballot.class).where("proposalId", eq(proposalId)), 10).size() >= 3))
                    .as("three ballots").isTrue();
            assertThat(votes.readAll(Template.of(VoteCapability.Ballot.class).where("proposalId", eq(proposalId)), 10))
                    .allSatisfy(b -> assertThat(b.option()).isEqualTo(Hall.BUY));

            // 4. A simulated approval and the trade order; with no desk the order stays.
            assertThat(Await.until(Duration.ofSeconds(60), () -> !all(orders, TradeOrder.class, "INQ-T1").isEmpty()))
                    .as("TradeOrder for INQ-T1").isTrue();
            TradeOrder order = all(orders, TradeOrder.class, "INQ-T1").get(0);
            assertThat(order.side()).isEqualTo(Hall.BUY);
            assertThat(order.instrument()).isEqualTo("shares");
            assertThat(order.quantity()).isEqualTo(100);
            assertThat(order.decisionId()).isEqualTo(proposalId);
            assertThat(all(orders, Approval.class, "INQ-T1")).singleElement()
                    .satisfies(a -> assertThat(a.approvedBy()).isEqualTo("simulated-operator"));
            // The chart and the dossier are commissioned once the fill window lapses (no desk here);
            // the deck follows the dossier, below.
            assertThat(Await.until(Duration.ofSeconds(40), () -> Services.report().stream()
                    .filter(spec -> !"deck".equals(spec.name()))
                    .allMatch(spec -> !all(tasks, spec.requestType(), "INQ-T1").isEmpty())))
                    .as("chart and report requests written").isTrue();
            assertThat(all(tasks, DeckRequest.class, "INQ-T1")).as("no deck before the dossier").isEmpty();
            Thread.sleep(3000);
            assertThat(all(orders, TradeOrder.class, "INQ-T1")).as("no desk formed: the order is not taken").hasSize(1);

            // 5. A fill from the (fake) desk folds into the book.
            orders.write(new Fill("INQ-T1", "ACME", Hall.BUY, 100, 101.25, "test-desk", 1, Instant.now()), HOUR,
                    Tags.of("INQ-T1", "ACME", "test-desk"));
            assertThat(Await.until(Duration.ofSeconds(60), () -> Reductions.current(orders, PositionBook.class,
                    PositionLedger.NAME, "ACME").map(e -> e.value().quantity() == 100).orElse(false)))
                    .as("PositionBook(ACME, 100)").isTrue();
            PositionBook book = Reductions.current(orders, PositionBook.class, PositionLedger.NAME, "ACME").orElseThrow().value();
            assertThat(book.fills()).isEqualTo(1);
            assertThat(book.notional()).isEqualTo(10125.0);

            // 6. The dossier closes the inquiry.
            reports.write(new Dossier("INQ-T1", "ACME", "# ACME dossier", List.of(), "test-report", Instant.now()), MONTH,
                    Tags.of("INQ-T1", "ACME", "report"));
            assertThat(Await.until(Duration.ofSeconds(60), () -> !all(reports, InquiryClosed.class, "INQ-T1").isEmpty()))
                    .as("InquiryClosed for INQ-T1").isTrue();
            InquiryClosed closed = all(reports, InquiryClosed.class, "INQ-T1").get(0);
            assertThat(closed.outcome()).isEqualTo("decided");
            assertThat(closed.summary()).contains("position buy");
            assertThat(Await.until(Duration.ofSeconds(20), () -> !all(tasks, DeckRequest.class, "INQ-T1").isEmpty()))
                    .as("the deck is requested from the dossier").isTrue();

            // 7. The recall rule: with a graph saying entity-lookup is fresh, the chair asks only x-search.
            try (ConnectorRuntime graph = new ConnectorRuntime(space(o1, Hall.DATA), o1.context().group().discovery(),
                    o1.identity(), "graph", new FakeGraph(), o1.context().group().id(), InstantSource.system(),
                    Duration.ofMinutes(5))) {
                graph.start();
                assertThat(Await.until(Duration.ofSeconds(60), () -> !discovery.find(AssetCard.class,
                        c -> Hall.ASSET_GRAPH.equals(c.asset())).isEmpty())).as("graph card visible").isTrue();
                Thread.sleep(1500);
                inquiries.write(new Inquiry("INQ-T2", "ACME", "Anything new on ACME?", 360, "", "test", Instant.now()),
                        HOUR, Tags.of("INQ-T2", "ACME", "test"));
                assertThat(Await.until(Duration.ofSeconds(60), () -> all(knowledge, EvidenceExpected.class, "INQ-T2").size() == 1))
                        .as("EvidenceExpected for INQ-T2").isTrue();
                EvidenceExpected second = all(knowledge, EvidenceExpected.class, "INQ-T2").get(0);
                assertThat(second.services()).isEqualTo(1);
                assertThat(second.serviceNames()).containsExactly("x-search");
                assertThat(Await.until(Duration.ofSeconds(60), () -> all(inquiries, EvidenceJoined.class, "INQ-T2").size() == 1))
                        .as("EvidenceJoined for INQ-T2").isTrue();
                assertThat(all(inquiries, EvidenceJoined.class, "INQ-T2").get(0).services()).containsExactly("x-search");
                assertThat(all(knowledge, ServiceDone.class, "INQ-T2")).extracting(ServiceDone::service)
                        .containsExactly("x-search");
            }
        }
    }
}
