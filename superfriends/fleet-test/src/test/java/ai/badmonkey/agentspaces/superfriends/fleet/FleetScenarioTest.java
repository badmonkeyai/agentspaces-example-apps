package ai.badmonkey.agentspaces.superfriends.fleet;

import ai.badmonkey.agentspaces.agent.capability.VoteClient;
import ai.badmonkey.agentspaces.agent.content.Manifest;
import ai.badmonkey.agentspaces.api.ad.AgentCard;
import ai.badmonkey.agentspaces.api.ad.AssetCard;
import ai.badmonkey.agentspaces.api.space.Lease;
import ai.badmonkey.agentspaces.api.space.Space;
import ai.badmonkey.agentspaces.api.space.Template;
import ai.badmonkey.agentspaces.capabilities.vote.VoteCapability;
import ai.badmonkey.agentspaces.common.id.PeerId;
import ai.badmonkey.agentspaces.content.Content;
import ai.badmonkey.agentspaces.content.Fetch;
import ai.badmonkey.agentspaces.superfriends.common.Await;
import ai.badmonkey.agentspaces.superfriends.common.Swarm;
import ai.badmonkey.agentspaces.superfriends.common.Tags;
import ai.badmonkey.agentspaces.superfriends.wire.Artifact;
import ai.badmonkey.agentspaces.superfriends.wire.Dossier;
import ai.badmonkey.agentspaces.superfriends.wire.EvidenceExpected;
import ai.badmonkey.agentspaces.superfriends.wire.EvidenceJoined;
import ai.badmonkey.agentspaces.superfriends.wire.FilingsRequest;
import ai.badmonkey.agentspaces.superfriends.wire.Finding;
import ai.badmonkey.agentspaces.superfriends.wire.Hall;
import ai.badmonkey.agentspaces.superfriends.wire.Inquiry;
import ai.badmonkey.agentspaces.superfriends.wire.InquiryClosed;
import ai.badmonkey.agentspaces.superfriends.wire.PositionBook;
import ai.badmonkey.agentspaces.superfriends.wire.SentimentScore;
import ai.badmonkey.agentspaces.superfriends.wire.ServiceDone;
import ai.badmonkey.agentspaces.superfriends.wire.Thesis;
import dev.langchain4j.data.message.UserMessage;
import dev.langchain4j.model.chat.request.ChatRequest;
import dev.langchain4j.model.chat.request.ChatRequestParameters;
import dev.langchain4j.model.chat.response.ChatResponse;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.MethodOrderer;
import org.junit.jupiter.api.Order;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestInstance;
import org.junit.jupiter.api.TestMethodOrder;
import org.junit.jupiter.api.Timeout;
import org.junit.jupiter.api.condition.EnabledIfSystemProperty;

import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

import static ai.badmonkey.agentspaces.api.space.Matchers.eq;
import static org.assertj.core.api.Assertions.assertThat;

/**
 * The whole fleet, each peer in its own JVM, driven from an observer in this one. Enabled with
 * {@code -Dsuperfriends.fleet=true} after every module is packaged ({@code mvn -q package} at the
 * project root), because it takes several minutes.
 */
@EnabledIfSystemProperty(named = "superfriends.fleet", matches = "true")
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
@TestMethodOrder(MethodOrderer.OrderAnnotation.class)
class FleetScenarioTest {

    private static final Duration STARTUP = Duration.ofSeconds(150);
    private static final Duration INQUIRY = Duration.ofSeconds(240);
    private static final int BASE = Integer.getInteger("superfriends.port-base", 7900);

    private Launcher launcher;
    private Observer observer;
    private String seeds;

    @BeforeAll
    void startFleet() throws Exception {
        launcher = new Launcher(Path.of(System.getProperty("superfriends.root", "..")));
        for (Launcher.Peer peer : List.of(Launcher.PLANNER, Launcher.GPT, Launcher.CLAUDE, Launcher.GROK, Launcher.GRAPH)) {
            assertThat(launcher.built(peer)).as("%s is packaged (mvn package at the project root)", peer.name()).isTrue();
        }
        String plannerBind = "127.0.0.1:" + (BASE + 1);
        seeds = plannerBind;
        launcher.start(Launcher.PLANNER, plannerBind, "", Map.of("SUPERFRIENDS_CONSOLE_PORT", Integer.toString(BASE + 90)));
        assertThat(Launcher.awaitListening(plannerBind, Duration.ofSeconds(60))).as("the planner listens on %s", plannerBind).isTrue();
        launcher.start(Launcher.GPT, "127.0.0.1:" + (BASE + 2), seeds, Map.of());
        launcher.start(Launcher.CLAUDE, "127.0.0.1:" + (BASE + 3), seeds, Map.of());
        launcher.start(Launcher.GROK, "127.0.0.1:" + (BASE + 4), seeds, Map.of());
        launcher.start(Launcher.GRAPH, "127.0.0.1:" + (BASE + 6), seeds,
                Map.of("SUPERFRIENDS_GRAPH_HTTP_PORT", Integer.toString(BASE + 93)));
        observer = Observer.start(List.of(seeds));

        Set<String> wanted = Set.of(Hall.ANALYST_GROK, Hall.ANALYST_GPT, Hall.ANALYST_CLAUDE, "x-search", "filings",
                "entity-lookup", "report", Hall.DESK_PLANNER, Hall.DESK_GPT, Hall.DESK_CLAUDE);
        boolean up = Await.until(STARTUP, () -> agentNames().containsAll(wanted) && assetNames().containsAll(
                Set.of(Hall.ASSET_GRAPH, Hall.ASSET_VECTORS)));
        assertThat(up).as("cards %s and assets %s; see fleet-test/target/logs", agentNames(), assetNames()).isTrue();
    }

    @AfterAll
    void stopFleet() {
        if (observer != null) {
            observer.close();
        }
        if (launcher != null) {
            launcher.close();
        }
    }

    @Test
    @Order(1)
    @Timeout(180)
    void theCommonRoomServesEveryVendorsModelToAnyPeer() {
        for (String model : Hall.MODELS) {
            ChatResponse response = observer.fleet().chatModel().chat(ChatRequest.builder()
                    .messages(UserMessage.from("Who are you?"))
                    .parameters(ChatRequestParameters.builder().modelName(model).build())
                    .build());
            String vendor = model.startsWith("grok") ? "grok" : model.startsWith("gpt") ? "gpt" : "claude";
            assertThat(response.aiMessage().text()).as(model).startsWith("(" + vendor + ")");
        }
    }

    @Test
    @Order(2)
    @Timeout(300)
    void aFirstInquiryIsGatheredVotedExecutedAndWrittenUp() {
        open("INQ-1", "ACME", "What is the street saying about ACME ahead of earnings, and should we hold?");
        EvidenceExpected expected = await(Hall.KNOWLEDGE, EvidenceExpected.class, "INQ-1", INQUIRY);
        assertThat(expected.services()).isEqualTo(8);           // every gather service but the absent web-search
        assertThat(expected.serviceNames()).doesNotContain("web-search");

        EvidenceJoined joined = await(Hall.INQUIRIES, EvidenceJoined.class, "INQ-1", INQUIRY);
        assertThat(joined.services()).hasSize(8);
        assertThat(joined.findings()).isGreaterThan(8);

        VoteCapability.Decision decision = awaitDecision("INQ-1");
        assertThat(decision.winner()).isEqualTo(Hall.BUY);
        assertThat(decision.tally()).containsEntry(Hall.BUY, 2).containsEntry(Hall.HOLD, 1);
        List<Thesis> theses = observer.space(Hall.KNOWLEDGE).readAll(
                Template.of(Thesis.class).where("inquiryId", eq("INQ-1")), 10);
        assertThat(theses).extracting(Thesis::author)
                .containsExactlyInAnyOrder(Hall.ANALYST_GROK, Hall.ANALYST_GPT, Hall.ANALYST_CLAUDE);

        Template<PositionBook> acme = Template.of(PositionBook.class).where("ticker", eq("ACME"));
        boolean filled = Await.until(INQUIRY, () -> observer.space(Hall.ORDERS).read(acme).isPresent());
        assertThat(filled).as("a fill folded into the ACME position (desk formed?)").isTrue();
        PositionBook book = observer.space(Hall.ORDERS).read(acme).orElseThrow();
        assertThat(book.quantity()).isEqualTo(100);
        assertThat(book.fills()).isEqualTo(1);
        assertThat(book.lastInquiryId()).isEqualTo("INQ-1");
        assertThat(book.lastFillBy()).isIn("planner", "gpt", "claude");

        // The auction: both grok and gpt offer social-sentiment; grok's home bid is the lower one, so grok
        // takes it, and it runs once (one score in signals). A take result is issued by the peer's space
        // writer ("<peer>/app" on every starter-built peer), so the taker is identified by peer id.
        assertThat(agentNames()).contains("social-sentiment", "social-sentiment-gpt");
        PeerId grok = observer.group().discovery().find(AgentCard.class, c -> "x-search".equals(c.agent().localName()))
                .get(0).issuer();
        List<Space.Issued<ServiceDone>> sentimentDone = observer.space(Hall.KNOWLEDGE).readAllIssued(
                Template.of(ServiceDone.class).where("inquiryId", eq("INQ-1")).where("service", eq("social-sentiment")), 5);
        assertThat(sentimentDone).hasSize(1);
        assertThat(sentimentDone.get(0).issuer().peer()).as("the lowest bidder (grok) took it").isEqualTo(grok);
        assertThat(observer.space(Hall.SIGNALS).readAll(Template.of(SentimentScore.class)
                .where("inquiryId", eq("INQ-1")), 5)).as("the task ran once").hasSize(1);

        Dossier dossier = await(Hall.REPORTS, Dossier.class, "INQ-1", INQUIRY);
        assertThat(dossier.markdown()).contains("Helix").contains("Theses").contains(Hall.BUY)
                .contains("last filled by");
        InquiryClosed closed = await(Hall.REPORTS, InquiryClosed.class, "INQ-1", Duration.ofSeconds(60));
        assertThat(closed.outcome()).isEqualTo("decided");

        // The content swarm: document-digest read the filings as files, so its claims cite them, and the
        // file pack is announced and fetched; dossier.md is the dossier record, byte for byte.
        List<Finding> digests = observer.space(Hall.KNOWLEDGE).readAll(
                Template.of(Finding.class).where("inquiryId", eq("INQ-1")).where("kind", eq("digest")), 10);
        assertThat(digests).isNotEmpty().allSatisfy(f -> assertThat(f.sources())
                .anySatisfy(src -> assertThat(src.url()).startsWith(Hall.SWARM_SCHEME)));
        Template<Artifact> pack = Template.of(Artifact.class).where("inquiryId", eq("INQ-1"));
        assertThat(Await.until(Duration.ofSeconds(60), () -> observer.space(Hall.REPORTS).readAll(pack, 10).stream()
                .map(Artifact::kind).collect(Collectors.toSet()).containsAll(Hall.PACK)))
                .as("the file pack %s", observer.space(Hall.REPORTS).readAll(pack, 10)).isTrue();
        Artifact dossierFile = observer.space(Hall.REPORTS).readAll(pack, 10).stream()
                .filter(a -> Hall.ARTIFACT_DOSSIER.equals(a.kind())).findFirst().orElseThrow();
        Content swarm = observer.swarm().orElseThrow();
        assertThat(new String(Swarm.read(swarm, dossierFile.root(), Duration.ofSeconds(60)).orElseThrow(),
                StandardCharsets.UTF_8)).isEqualTo(dossier.markdown());

        // Asset answers are leased for the card's freshness window (5 s for the graph, 5 m for the vectors), so an early empty answer can linger.
        boolean covered = Await.until(Duration.ofSeconds(90), () -> observer.assets().coverage("ACME").stream()
                .map(r -> r.get("service")).collect(Collectors.toSet()).containsAll(Set.of("x-search", "filings", "entity-lookup")));
        assertThat(covered).as("graph coverage for ACME: %s", observer.assets().coverage("ACME")).isTrue();
    }

    @Test
    @Order(3)
    @Timeout(300)
    void aRepeatInquiryAsksTheGraphFirstAndRunsOnlyThePerishableServices() {
        open("INQ-2", "ACME", "Anything new on ACME since this morning?");
        EvidenceExpected expected = await(Hall.KNOWLEDGE, EvidenceExpected.class, "INQ-2", INQUIRY);
        assertThat(expected.serviceNames()).containsExactlyInAnyOrder("x-search", "social-sentiment", "buzz");
        VoteCapability.Decision decision = awaitDecision("INQ-2");
        assertThat(decision.winner()).isEqualTo(Hall.BUY);
        assertThat(observer.space(Hall.TASKS).readAll(Template.of(FilingsRequest.class)
                .where("inquiryId", eq("INQ-2")), 10)).isEmpty();
    }

    @Test
    @Order(4)
    @Timeout(360)
    void aNewcomerServiceIsPickedUpByTheRunningChair() throws Exception {
        assertThat(launcher.built(Launcher.SEARCH)).isTrue();
        launcher.start(Launcher.SEARCH, "127.0.0.1:" + (BASE + 5), seeds, Map.of());
        assertThat(Await.until(STARTUP, () -> agentNames().contains("web-search"))).isTrue();
        open("INQ-3", "NIMBUS", "Is the Nimbus CFO departure a reason to sell?");
        EvidenceExpected expected = await(Hall.KNOWLEDGE, EvidenceExpected.class, "INQ-3", INQUIRY);
        assertThat(expected.serviceNames()).contains("web-search");
        VoteCapability.Decision decision = awaitDecision("INQ-3");
        assertThat(decision.winner()).isEqualTo(Hall.SELL);
        List<Finding> web = observer.space(Hall.KNOWLEDGE).readAll(
                Template.of(Finding.class).where("inquiryId", eq("INQ-3")).where("kind", eq("web")), 10);
        assertThat(web).isNotEmpty();
        Dossier dossier = await(Hall.REPORTS, Dossier.class, "INQ-3", INQUIRY);
        assertThat(dossier.markdown()).contains("status history");
    }

    @Test
    @Order(5)
    @Timeout(240)
    void aFilingOutlivesThePeerThatPublishedIt() {
        // gpt's filing room published the ACME filings; claude fetched them for INQ-1's digest and now
        // serves them too. With gpt killed, the observer still fetches a filing, from claude alone.
        Content swarm = observer.swarm().orElseThrow();
        List<Manifest> files = Swarm.filings(swarm, "ACME");
        assertThat(files).hasSize(3);
        Manifest file = files.get(0);
        assertThat(file.pieces()).isGreaterThan(1);
        assertThat(Await.until(Duration.ofSeconds(60), () -> swarm.describe(file.root())
                .map(d -> d.completeHolders() >= 2).orElse(false)))
                .as("gpt and claude both hold %s: %s", file.name(), swarm.describe(file.root())).isTrue();
        PeerId gpt = issuerOf("filings");
        PeerId claude = issuerOf("document-digest");

        launcher.kill(Launcher.GPT.name());
        Fetch fetch = swarm.fetch(file.root());
        boolean complete;
        try {
            complete = fetch.await(Duration.ofSeconds(120));
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new AssertionError(e);
        }
        assertThat(complete).as("%s after gpt left: %s", file.name(), fetch.progress()).isTrue();
        // gpt's holding has not lapsed yet, so the fetch may open a session to it; it serves nothing.
        assertThat(fetch.progress().bytesBySource().getOrDefault(gpt, 0L)).as("bytes from gpt").isZero();
        assertThat(fetch.progress().bytesBySource()).as("bytes by source").containsEntry(claude, file.size());
        assertThat(Swarm.read(swarm, file.root(), Duration.ofSeconds(10)).orElseThrow()).hasSize((int) file.size());
    }

    private PeerId issuerOf(String agent) {
        return observer.group().discovery().find(AgentCard.class, c -> agent.equals(c.agent().localName())).get(0).issuer();
    }

    private void open(String inquiryId, String ticker, String question) {
        observer.space(Hall.INQUIRIES).write(new Inquiry(inquiryId, ticker, question, 360, "", "fleet-test", Instant.now()),
                Lease.of(Duration.ofHours(1)), Tags.of(inquiryId, ticker, ""));
    }

    private <T> T await(String space, Class<T> type, String inquiryId, Duration timeout) {
        Template<T> template = Template.of(type).where("inquiryId", eq(inquiryId));
        boolean present = Await.until(timeout, () -> observer.space(space).read(template).isPresent());
        assertThat(present).as("%s for %s in %s within %s", type.getSimpleName(), inquiryId, space, timeout).isTrue();
        return observer.space(space).read(template).orElseThrow();
    }

    private VoteCapability.Decision awaitDecision(String inquiryId) {
        VoteClient votes = observer.group().capability(VoteClient.class);
        String id = Hall.positionProposal(inquiryId);
        boolean decided = Await.until(INQUIRY, () -> votes.decision(id).isPresent());
        assertThat(decided).as("decision on %s (tally %s)", id, votes.tally(id)).isTrue();
        return votes.decision(id).orElseThrow();
    }

    private Set<String> agentNames() {
        return observer.group().discovery().find(AgentCard.class, c -> true).stream()
                .map(c -> c.agent().localName()).collect(Collectors.toSet());
    }

    private Set<String> assetNames() {
        return observer.group().discovery().find(AssetCard.class, c -> true).stream()
                .map(AssetCard::asset).collect(Collectors.toSet());
    }
}
