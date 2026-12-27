package ai.badmonkey.agentspaces.superfriends.gpt;

import ai.badmonkey.agentspaces.agent.AgentSpaces;
import ai.badmonkey.agentspaces.agent.annotation.AgentSpec;
import ai.badmonkey.agentspaces.agent.annotation.SpaceNotify;
import ai.badmonkey.agentspaces.agent.capability.VoteClient;
import ai.badmonkey.agentspaces.api.ad.AgentCard;
import ai.badmonkey.agentspaces.api.ad.AssetCard;
import ai.badmonkey.agentspaces.api.space.Lease;
import ai.badmonkey.agentspaces.api.space.Matchers;
import ai.badmonkey.agentspaces.api.space.Space;
import ai.badmonkey.agentspaces.api.space.Template;
import ai.badmonkey.agentspaces.agent.content.Manifest;
import ai.badmonkey.agentspaces.connect.DataQueryClient;
import ai.badmonkey.agentspaces.content.Content;
import ai.badmonkey.agentspaces.runtime.FleetRuntime;
import ai.badmonkey.agentspaces.runtime.PropertiesLoader;
import ai.badmonkey.agentspaces.springai.model.ModelServer;
import ai.badmonkey.agentspaces.superfriends.common.Await;
import ai.badmonkey.agentspaces.superfriends.common.FilingDocuments;
import ai.badmonkey.agentspaces.superfriends.common.Rendezvous;
import ai.badmonkey.agentspaces.superfriends.common.Swarm;
import ai.badmonkey.agentspaces.superfriends.common.Tags;
import ai.badmonkey.agentspaces.superfriends.wire.Artifact;
import ai.badmonkey.agentspaces.superfriends.wire.Chart;
import ai.badmonkey.agentspaces.superfriends.wire.ChartRequest;
import ai.badmonkey.agentspaces.superfriends.wire.FilingsRequest;
import ai.badmonkey.agentspaces.superfriends.wire.Fill;
import ai.badmonkey.agentspaces.superfriends.wire.Finding;
import ai.badmonkey.agentspaces.superfriends.wire.FundamentalsRequest;
import ai.badmonkey.agentspaces.superfriends.wire.Hall;
import ai.badmonkey.agentspaces.superfriends.wire.OptionsChainRequest;
import ai.badmonkey.agentspaces.superfriends.wire.Relation;
import ai.badmonkey.agentspaces.superfriends.wire.ServiceDone;
import ai.badmonkey.agentspaces.superfriends.wire.Thesis;
import ai.badmonkey.agentspaces.superfriends.wire.TradeOrder;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.boot.builder.SpringApplicationBuilder;
import org.springframework.context.ConfigurableApplicationContext;

import java.io.IOException;
import java.net.ServerSocket;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.time.Duration;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Level 0: the gpt peer beside a plain-Java observer that founds the group. The observer writes
 * requests, proposes the position vote and queries the vectors asset; every assertion reads a
 * space (CONTRACT.md section 10).
 */
class GptAppTest {

    private static final String INQUIRY = "INQ-T1";
    private static final String TICKER = "ACME";
    private static final Lease HOUR = Lease.of(Duration.ofHours(1));
    private static final Duration WAIT = Duration.ofSeconds(60);

    private static int freePort() {
        try (ServerSocket socket = new ServerSocket(0, 50, java.net.InetAddress.getLoopbackAddress())) {
            return socket.getLocalPort();
        } catch (IOException e) {
            throw new IllegalStateException(e);
        }
    }

    /** The observer: a FleetRuntime founding the group with the twelve spaces and a content swarm in memory. */
    private static Map<String, Object> observer(int port) {
        Map<String, Object> p = peer(port, 0);
        p.put("agentspaces.content.enabled", "true");
        p.put("agentspaces.content.piece-size", Integer.toString(Hall.SWARM_PIECE_SIZE));
        p.put("agentspaces.content.store.backends[0]", "memory");
        return p;
    }

    private static Map<String, Object> peer(int port, int seedPort) {
        Map<String, Object> p = new HashMap<>();
        p.put("agentspaces.bind", "127.0.0.1:" + port);
        if (seedPort > 0) {
            p.put("agentspaces.groups[0].seeds[0]", "127.0.0.1:" + seedPort);
        }
        p.put("agentspaces.tick-millis", "250");
        p.put("agentspaces.security.profile", "dev-local");
        p.put("agentspaces.groups[0].name", Hall.GROUP);
        p.put("agentspaces.groups[0].founding", Hall.FOUNDING);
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

    @Test
    @Timeout(230)
    void thePeerServesTheHallAtLevelZero(@TempDir Path contentDir) {
        int observerPort = freePort();
        int gptPort = freePort();
        try (FleetRuntime observer = FleetRuntime.start(PropertiesLoader.flat(observer(observerPort)))) {
            ConfigurableApplicationContext app = new SpringApplicationBuilder(GptApp.class)
                    .properties(Map.of(
                            "SUPERFRIENDS_BIND", "127.0.0.1:" + gptPort,
                            "SUPERFRIENDS_SEEDS", "127.0.0.1:" + observerPort,
                            "SUPERFRIENDS_DESK_TIMEOUT", "2s",
                            // A fresh file store: the default (target/content) keeps the files of earlier runs.
                            "SUPERFRIENDS_CONTENT_DIR", contentDir.toString()))
                    .run();
            try {
                AgentSpaces.GroupContext group = observer.context().group();
                Space tasks = group.space(Hall.TASKS);
                Space knowledge = group.space(Hall.KNOWLEDGE);
                Space reports = group.space(Hall.REPORTS);

                // The peer's cards arrive: the services and the vectors asset.
                assertThat(Await.until(WAIT, () -> !group.discovery()
                        .find(AgentCard.class, c -> "filings".equals(c.agent().localName())).isEmpty()))
                        .as("the filings card is visible to the observer").isTrue();
                assertThat(Await.until(WAIT, () -> !group.discovery()
                        .find(AssetCard.class, c -> Hall.ASSET_VECTORS.equals(c.asset())).isEmpty()))
                        .as("the vectors asset card is visible to the observer").isTrue();

                // (a) filings: one ServiceDone, three filing findings, the officer relations.
                tasks.write(new FilingsRequest(INQUIRY, TICKER, "10-K"), HOUR, Tags.of(INQUIRY, TICKER, "filings"));
                assertThat(Await.until(WAIT, () -> done(knowledge, "filings").size() == 1)).as("filings done").isTrue();
                assertThat(done(knowledge, "filings").get(0).findings()).isEqualTo(3);
                assertThat(findings(knowledge, "filing")).hasSize(3)
                        .allSatisfy(f -> {
                            assertThat(f.sources()).isNotEmpty();
                            assertThat(f.about()).contains(ai.badmonkey.agentspaces.superfriends.wire.Ref.ticker(TICKER));
                        });
                List<Relation> relations = knowledge.readAll(
                        Template.of(Relation.class).where("inquiryId", Matchers.eq(INQUIRY)), 100);
                assertThat(relations).hasSizeGreaterThanOrEqualTo(2)
                        .allSatisfy(r -> assertThat(r.predicate()).isIn("ceo", "cfo", "chair"));

                // (a2) the filing room: every fixture filing is a file in the swarm, cited by its finding,
                // and the observer fetches one and reads the same narrative the room published.
                Content swarm = Swarm.of(group).orElseThrow();
                assertThat(Await.until(WAIT, () -> Swarm.filings(swarm, TICKER).size() == 3
                        && Swarm.filings(swarm, "NIMBUS").size() == 3)).as("six filings in the swarm").isTrue();
                assertThat(findings(knowledge, "filing")).allSatisfy(f -> assertThat(f.sources())
                        .anySatisfy(src -> assertThat(src.url()).startsWith(Hall.SWARM_SCHEME)));
                Manifest file = Swarm.filings(swarm, TICKER).get(0);
                assertThat(file.pieces()).as("a filing travels as several pieces").isGreaterThan(1);
                byte[] bytes = Swarm.read(swarm, file.root(), WAIT).orElseThrow();
                assertThat(bytes).hasSize((int) file.size());
                assertThat(FilingDocuments.narrative(bytes)).startsWith("FIXTURE FILING").contains("ACME Robotics");

                // (b) fundamentals and options-chain.
                tasks.write(new FundamentalsRequest(INQUIRY, TICKER), HOUR, Tags.of(INQUIRY, TICKER, "fundamentals"));
                tasks.write(new OptionsChainRequest(INQUIRY, TICKER), HOUR, Tags.of(INQUIRY, TICKER, "options-chain"));
                assertThat(Await.until(WAIT, () -> done(knowledge, "fundamentals").size() == 1
                        && done(knowledge, "options-chain").size() == 1)).as("fundamentals and options done").isTrue();
                assertThat(findings(knowledge, "fundamental")).hasSize(1);
                assertThat(findings(knowledge, "option")).hasSize(1);

                // (c) chart: a Chart in reports whose svg is an SVG.
                tasks.write(new ChartRequest(INQUIRY, TICKER), HOUR, Tags.of(INQUIRY, TICKER, "chart"));
                assertThat(Await.until(WAIT, () -> !reports.readAll(
                        Template.of(Chart.class).where("inquiryId", Matchers.eq(INQUIRY)), 10).isEmpty()))
                        .as("chart written").isTrue();
                Chart chart = reports.readAll(Template.of(Chart.class).where("inquiryId", Matchers.eq(INQUIRY)), 10)
                        .get(0);
                assertThat(chart.svg()).contains("<svg").contains("<polyline");
                assertThat(chart.title()).contains(TICKER);
                // ... and chart.svg in the swarm, announced for the inquiry's file pack.
                Template<Artifact> announced = Template.of(Artifact.class).where("inquiryId", Matchers.eq(INQUIRY))
                        .where("kind", Matchers.eq(Hall.ARTIFACT_CHART));
                assertThat(Await.until(WAIT, () -> reports.read(announced).isPresent())).as("chart announced").isTrue();
                Artifact svg = reports.read(announced).orElseThrow();
                assertThat(svg.name()).isEqualTo("chart.svg");
                assertThat(new String(Swarm.read(swarm, svg.root(), WAIT).orElseThrow(), StandardCharsets.UTF_8))
                        .isEqualTo(chart.svg());

                // (d) the ballot: the observer proposes, analyst-gpt writes a Thesis and votes buy.
                VoteClient votes = group.capability(VoteClient.class);
                String proposalId = Hall.positionProposal(INQUIRY);
                votes.propose(proposalId, "ticker=" + TICKER + ";inquiry=" + INQUIRY + ";findings=5;sentiment=0.32",
                        Hall.POSITIONS, 1, Lease.of(Duration.ofMinutes(30)));
                assertThat(Await.until(WAIT, () -> !theses(knowledge).isEmpty())).as("thesis written").isTrue();
                Thesis thesis = theses(knowledge).get(0);
                assertThat(thesis.author()).isEqualTo(Hall.ANALYST_GPT);
                assertThat(thesis.position()).isEqualTo(Hall.BUY);
                assertThat(thesis.ticker()).isEqualTo(TICKER);
                assertThat(Await.until(WAIT, () -> votes.decision(proposalId).isPresent())).as("decided").isTrue();
                assertThat(votes.decision(proposalId).orElseThrow().winner()).isEqualTo(Hall.BUY);

                // (e) the vectors asset answers a semantic query from the observer.
                DataQueryClient data = new DataQueryClient(group.space(Hall.DATA), "test");
                List<Map<String, String>> rows = List.of();
                for (int attempt = 0; attempt < 5 && rows.isEmpty(); attempt++) {
                    Map<String, String> params = new HashMap<>(Map.of("query", "actuator supplier delay", "topK", "2"));
                    if (attempt > 0) {
                        params.put("attempt", Integer.toString(attempt));
                    }
                    Optional<DataQueryClient.Fetched> fetched = data.fetch(Hall.ASSET_VECTORS, params,
                            Duration.ofSeconds(10));
                    if (fetched.isPresent() && fetched.get().result().error() == null) {
                        rows = fetched.get().result().rows();
                    }
                }
                assertThat(rows).as("vectors rows").isNotEmpty();
                assertThat(rows).anySatisfy(row -> assertThat(row.get("text")).contains("Helix"));
                assertThat(rows.get(0)).containsKeys("inquiryId", "ticker", "kind", "service");

                // (f) the model server for gpt-5 is running on the peer.
                assertThat(app.getBean(ModelServer.class).isRunning()).isTrue();
                // The desk timed out (no other volunteers here) and the peer carried on.
                assertThat(app.getBean(Desk.class).formed()).isFalse();
            } finally {
                app.close();
            }
        }
    }

    /** A stand-in for another peer's desk volunteer (the planner's or claude's). */
    @AgentSpec(name = "desk-stand-in", description = "A desk volunteer on a plain-Java peer")
    public static final class StandInVolunteer {
        @SpaceNotify(space = Hall.ORDERS)
        public void onFill(Fill fill) {
        }
    }

    /**
     * The desk: two plain-Java peers volunteer as desk-planner and desk-claude and form the same
     * desk, so the gpt peer's rendezvous completes, its executor binds, and a trade order written
     * by the observer is filled exactly once at the fixture's last price.
     */
    @Test
    @Timeout(230)
    void theDeskFormsOverThreePeersAndFillsAnOrderOnce() {
        int observerPort = freePort();
        int secondPort = freePort();
        int gptPort = freePort();
        try (FleetRuntime observer = FleetRuntime.start(PropertiesLoader.flat(observer(observerPort)));
             FleetRuntime second = FleetRuntime.start(PropertiesLoader.flat(peer(secondPort, observerPort)))) {
            observer.context().group().bind(new StandInVolunteer(), Hall.DESK_PLANNER);
            second.context().group().bind(new StandInVolunteer(), Hall.DESK_CLAUDE);
            ConfigurableApplicationContext app = new SpringApplicationBuilder(GptApp.class)
                    .properties(Map.of(
                            "SUPERFRIENDS_BIND", "127.0.0.1:" + gptPort,
                            "SUPERFRIENDS_SEEDS", "127.0.0.1:" + observerPort,
                            "SUPERFRIENDS_DESK_TIMEOUT", "60s"))
                    .run();
            try {
                // The other two desks form the same log (as the planner and claude peers do).
                Thread planner = new Thread(() -> Rendezvous.formDesk(observer.context().group(), observer.identity(),
                        "executor-planner", Hall.DESKS, Duration.ofSeconds(60)), "desk-planner");
                Thread claude = new Thread(() -> Rendezvous.formDesk(second.context().group(), second.identity(),
                        "executor-claude", Hall.DESKS, Duration.ofSeconds(60)), "desk-claude");
                planner.start();
                claude.start();
                Desk desk = app.getBean(Desk.class);
                assertThat(Await.until(Duration.ofSeconds(90), desk::formed)).as("the gpt desk formed").isTrue();
                AgentSpaces.GroupContext group = observer.context().group();
                assertThat(Await.until(WAIT, () -> !group.discovery()
                        .find(AgentCard.class, c -> Executor.NAME.equals(c.agent().localName())).isEmpty()))
                        .as("the executor card is visible").isTrue();

                Space orders = group.space(Hall.ORDERS);
                orders.write(new TradeOrder(INQUIRY, TICKER, Hall.BUY, "shares", 100, Hall.positionProposal(INQUIRY)),
                        HOUR, Tags.of(INQUIRY, TICKER, "planner"));
                assertThat(Await.until(Duration.ofSeconds(90), () -> !fills(orders).isEmpty())).as("filled").isTrue();
                Await.sleep(Duration.ofSeconds(3));
                List<Fill> fills = fills(orders);
                assertThat(fills).hasSize(1);
                Fill fill = fills.get(0);
                assertThat(fill.filledBy()).isEqualTo("gpt");
                assertThat(fill.side()).isEqualTo(Hall.BUY);
                assertThat(fill.quantity()).isEqualTo(100);
                assertThat(fill.price()).isEqualTo(124.0);
                assertThat(fill.logIndex()).isGreaterThan(0);
            } finally {
                app.close();
            }
        }
    }

    private static List<Fill> fills(Space orders) {
        return orders.readAll(Template.of(Fill.class).where("inquiryId", Matchers.eq(INQUIRY)), 10);
    }

    private static List<ServiceDone> done(Space knowledge, String service) {
        return knowledge.readAll(Template.of(ServiceDone.class)
                .where("inquiryId", Matchers.eq(INQUIRY)).where("service", Matchers.eq(service)), 10);
    }

    private static List<Finding> findings(Space knowledge, String kind) {
        return knowledge.readAll(Template.of(Finding.class)
                .where("inquiryId", Matchers.eq(INQUIRY)).where("kind", Matchers.eq(kind)), 100);
    }

    private static List<Thesis> theses(Space knowledge) {
        return knowledge.readAll(Template.of(Thesis.class).where("inquiryId", Matchers.eq(INQUIRY)), 10);
    }
}
