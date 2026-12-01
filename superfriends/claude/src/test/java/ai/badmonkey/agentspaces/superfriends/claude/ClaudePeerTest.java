package ai.badmonkey.agentspaces.superfriends.claude;

import ai.badmonkey.agentspaces.agent.capability.VoteClient;
import ai.badmonkey.agentspaces.langchain4j.model.ModelCatalog;
import ai.badmonkey.agentspaces.langchain4j.model.ModelServer;
import ai.badmonkey.agentspaces.api.space.Lease;
import ai.badmonkey.agentspaces.api.space.Space;
import ai.badmonkey.agentspaces.api.space.Template;
import ai.badmonkey.agentspaces.content.Content;
import ai.badmonkey.agentspaces.runtime.FleetRuntime;
import ai.badmonkey.agentspaces.runtime.PropertiesLoader;
import ai.badmonkey.agentspaces.superfriends.common.Await;
import ai.badmonkey.agentspaces.superfriends.common.FilingDocuments;
import ai.badmonkey.agentspaces.superfriends.common.Fixture;
import ai.badmonkey.agentspaces.superfriends.common.Fixtures;
import ai.badmonkey.agentspaces.superfriends.common.Swarm;
import ai.badmonkey.agentspaces.superfriends.common.Tags;
import ai.badmonkey.agentspaces.superfriends.wire.Artifact;
import ai.badmonkey.agentspaces.superfriends.wire.Deck;
import ai.badmonkey.agentspaces.superfriends.wire.DeckRequest;
import ai.badmonkey.agentspaces.superfriends.wire.DocumentDigestRequest;
import ai.badmonkey.agentspaces.superfriends.wire.Dossier;
import ai.badmonkey.agentspaces.superfriends.wire.Entity;
import ai.badmonkey.agentspaces.superfriends.wire.EntityLookupRequest;
import ai.badmonkey.agentspaces.superfriends.wire.Finding;
import ai.badmonkey.agentspaces.superfriends.wire.Hall;
import ai.badmonkey.agentspaces.superfriends.wire.Ref;
import ai.badmonkey.agentspaces.superfriends.wire.Relation;
import ai.badmonkey.agentspaces.superfriends.wire.ReportRequest;
import ai.badmonkey.agentspaces.superfriends.wire.ServiceDone;
import ai.badmonkey.agentspaces.superfriends.wire.Source;
import ai.badmonkey.agentspaces.superfriends.wire.Thesis;
import dev.langchain4j.model.chat.ChatModel;
import io.micronaut.context.ApplicationContext;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.MethodOrderer;
import org.junit.jupiter.api.Order;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestInstance;
import org.junit.jupiter.api.TestMethodOrder;
import org.junit.jupiter.api.Timeout;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.net.ServerSocket;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.Instant;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import static ai.badmonkey.agentspaces.api.space.Matchers.eq;
import static org.assertj.core.api.Assertions.assertThat;

/**
 * CONTRACT.md section 10: the claude peer in-JVM at level 0 beside an observer, a plain-Java
 * FleetRuntime founded on a free port with the twelve spaces. The observer writes requests and
 * reads results; for the ballot it proposes through VoteClient and awaits the Thesis. Everything
 * is asserted by reading spaces.
 */
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
@TestMethodOrder(MethodOrderer.OrderAnnotation.class)
class ClaudePeerTest {

    private static final String INQUIRY = "INQ-T1";
    private static final String TICKER = "ACME";
    private static final Duration WAIT = Duration.ofSeconds(60);
    private static final Lease HOUR = Lease.of(Duration.ofHours(1));

    private FleetRuntime observer;
    private ApplicationContext peer;

    @BeforeAll
    void start() {
        int observerPort = freePort();
        observer = FleetRuntime.start(PropertiesLoader.flat(observerProperties(observerPort)));
        Map<String, Object> props = new HashMap<>();
        props.put("agentspaces.bind", "127.0.0.1:" + freePort());
        props.put("agentspaces.groups[0].seeds", "127.0.0.1:" + observerPort);
        props.put("superfriends.scripted", "true");
        props.put("langchain4j.anthropic.enabled", "false");
        props.put("superfriends.desk.timeout", "2s");
        props.put("micronaut.server.port", "-1");
        peer = ApplicationContext.run(props);
        // The peer's cards (the four services, the analyst, the desk volunteer) reach the observer.
        assertThat(Await.until(WAIT, () -> observer.context().group().discovery()
                .find(ai.badmonkey.agentspaces.api.ad.AgentCard.class, c -> Hall.ANALYST_CLAUDE.equals(c.agent().localName()))
                .size() == 1)).as("analyst-claude card visible to the observer").isTrue();
    }

    @AfterAll
    void stop() {
        if (peer != null) {
            peer.close();
        }
        if (observer != null) {
            observer.close();
        }
    }

    private Space space(String name) {
        return observer.context().group().space(name);
    }

    @Test
    @Order(1)
    @Timeout(120)
    void entityLookupWritesEntitiesRelationsAndOneServiceDone() {
        space(Hall.TASKS).write(new EntityLookupRequest(INQUIRY, TICKER), HOUR, Tags.of(INQUIRY, TICKER, "entity-lookup"));
        Template<ServiceDone> done = Template.of(ServiceDone.class).where("inquiryId", eq(INQUIRY))
                .where("service", eq("entity-lookup"));
        assertThat(Await.until(WAIT, () -> !space(Hall.KNOWLEDGE).readAll(done, 10).isEmpty())).isTrue();
        assertThat(space(Hall.KNOWLEDGE).readAll(done, 10)).hasSize(1)
                .first().satisfies(d -> assertThat(d.ticker()).isEqualTo(TICKER));

        Template<Entity> entities = Template.of(Entity.class).whereTag(Hall.TAG_INQUIRY, eq(INQUIRY));
        Template<Relation> relations = Template.of(Relation.class).whereTag(Hall.TAG_INQUIRY, eq(INQUIRY));
        assertThat(Await.until(WAIT, () -> space(Hall.KNOWLEDGE).readAll(entities, 50).size() >= 4
                && space(Hall.KNOWLEDGE).readAll(relations, 50).size() >= 7)).isTrue();
        assertThat(space(Hall.KNOWLEDGE).readAll(entities, 50)).extracting(Entity::name).contains("ACME Robotics", "Dana Vale");
        assertThat(space(Hall.KNOWLEDGE).readAll(relations, 50)).extracting(Relation::predicate).contains("ceo", "cfo", "chair");
        Template<Finding> entityFinding = Template.of(Finding.class).where("inquiryId", eq(INQUIRY)).where("kind", eq("entity"));
        assertThat(space(Hall.KNOWLEDGE).readAll(entityFinding, 10)).hasSize(1)
                .first().satisfies(f -> {
                    assertThat(f.about()).contains(Ref.ticker(TICKER));
                    assertThat(f.sources()).isNotEmpty();
                });
    }

    @Test
    @Order(2)
    @Timeout(120)
    void documentDigestWritesOneFindingPerClaim() {
        // The observer stands in for gpt's filing room: the ACME filings as files in the swarm.
        Content swarm = Swarm.of(observer.context().group()).orElseThrow();
        Fixture acme = Fixtures.of(TICKER);
        for (Fixture.Filing filing : acme.filings()) {
            Map<String, String> attrs = new LinkedHashMap<>(Map.of("kind", Hall.ARTIFACT_FILING, "ticker", TICKER,
                    "form", filing.form(), "url", filing.url()));
            swarm.publish(FilingDocuments.document(acme, filing),
                    Swarm.options(FilingDocuments.name(acme, filing), FilingDocuments.MEDIA_TYPE, attrs));
        }
        space(Hall.TASKS).write(new DocumentDigestRequest(INQUIRY, TICKER, "latest-10-K"), HOUR,
                Tags.of(INQUIRY, TICKER, "document-digest"));
        Template<Finding> digests = Template.of(Finding.class).where("inquiryId", eq(INQUIRY)).where("kind", eq("digest"));
        assertThat(Await.until(WAIT, () -> space(Hall.KNOWLEDGE).readAll(digests, 20).size() == 3)).isTrue();
        assertThat(space(Hall.KNOWLEDGE).readAll(digests, 20)).allSatisfy(f -> {
            assertThat(f.service()).isEqualTo("document-digest");
            // The claim's EDGAR URL, and the filing's file in the swarm that claude fetched and read.
            assertThat(f.sources()).hasSize(2);
            assertThat(f.sources().get(0).url()).startsWith("https://");
            assertThat(f.sources().get(1).url()).startsWith(Hall.SWARM_SCHEME);
            assertThat(f.about()).contains(Ref.ticker(TICKER));
        });
        Template<ServiceDone> done = Template.of(ServiceDone.class).where("inquiryId", eq(INQUIRY))
                .where("service", eq("document-digest"));
        assertThat(Await.until(WAIT, () -> !space(Hall.KNOWLEDGE).readAll(done, 10).isEmpty())).isTrue();
        assertThat(space(Hall.KNOWLEDGE).readAll(done, 10)).singleElement()
                .satisfies(d -> assertThat(d.findings()).isEqualTo(3));
    }

    @Test
    @Order(3)
    @Timeout(120)
    void reportWritesTheDossierAndDeckWritesMarp() {
        Instant now = Instant.now();
        String textA = "ACME guided revenue growth of 22 percent for the next fiscal year.";
        String textB = "Short interest in ACME fell to 3 percent of the float.";
        Space knowledge = space(Hall.KNOWLEDGE);
        knowledge.write(new Finding(INQUIRY, "filings", TICKER, "filing", textA, List.of(Ref.ticker(TICKER)),
                List.of(Source.url("https://www.sec.gov/acme/10-K", "ACME 10-K")), 0.9, now), HOUR,
                Tags.of(INQUIRY, TICKER, "filings"));
        knowledge.write(new Finding(INQUIRY, "x-search", TICKER, "post", textB, List.of(Ref.ticker(TICKER)),
                List.of(Source.url("https://x.com/acme/status/1", "post")), 0.6, now), HOUR,
                Tags.of(INQUIRY, TICKER, "x-search"));
        knowledge.write(new Thesis(INQUIRY, TICKER, Hall.ANALYST_GPT, Hall.BUY, "Cheap on earnings.", 0.7, List.of(), now),
                HOUR, Tags.of(INQUIRY, TICKER, Hall.ANALYST_GPT));
        assertThat(Await.until(WAIT, () -> knowledge.readAll(Template.of(Thesis.class).where("inquiryId", eq(INQUIRY)), 10).size() >= 1)).isTrue();

        space(Hall.TASKS).write(new ReportRequest(INQUIRY, TICKER), HOUR, Tags.of(INQUIRY, TICKER, "report"));
        Template<Dossier> dossiers = Template.of(Dossier.class).where("inquiryId", eq(INQUIRY));
        assertThat(Await.until(WAIT, () -> !space(Hall.REPORTS).readAll(dossiers, 5).isEmpty())).isTrue();
        Dossier dossier = space(Hall.REPORTS).readAll(dossiers, 5).get(0);
        assertThat(dossier.ticker()).isEqualTo(TICKER);
        assertThat(dossier.markdown()).contains("## Summary").contains(textA).contains(textB).contains("## Theses")
                .contains(Hall.ANALYST_GPT).contains("## Decision").contains("## Position").contains("## Sentiment")
                .contains("## Sources").contains("https://www.sec.gov/acme/10-K");
        // Five findings so far: one entity, three digests, two seeded; the ids are knowledge entry ids.
        assertThat(dossier.findingIds()).hasSizeGreaterThanOrEqualTo(6).doesNotContainNull();
        assertThat(packFile(Hall.ARTIFACT_DOSSIER)).isEqualTo(dossier.markdown());

        space(Hall.TASKS).write(new DeckRequest(INQUIRY, TICKER), HOUR, Tags.of(INQUIRY, TICKER, "deck"));
        Template<Deck> decks = Template.of(Deck.class).where("inquiryId", eq(INQUIRY));
        assertThat(Await.until(WAIT, () -> !space(Hall.REPORTS).readAll(decks, 5).isEmpty())).isTrue();
        Deck deck = space(Hall.REPORTS).readAll(decks, 5).get(0);
        assertThat(deck.markdown()).startsWith("---").contains("ACME Robotics");
        assertThat(packFile(Hall.ARTIFACT_DECK)).isEqualTo(deck.markdown());
    }

    /** A file of the inquiry's pack, fetched by the observer from the swarm. */
    private String packFile(String kind) {
        Template<Artifact> announced = Template.of(Artifact.class).where("inquiryId", eq(INQUIRY)).where("kind", eq(kind));
        assertThat(Await.until(WAIT, () -> space(Hall.REPORTS).read(announced).isPresent())).as("%s announced", kind).isTrue();
        Artifact artifact = space(Hall.REPORTS).read(announced).orElseThrow();
        assertThat(artifact.publisher()).isEqualTo("claude");
        Content swarm = Swarm.of(observer.context().group()).orElseThrow();
        return new String(Swarm.read(swarm, artifact.root(), WAIT).orElseThrow(), StandardCharsets.UTF_8);
    }

    @Test
    @Order(4)
    @Timeout(120)
    void theAnalystWritesAThesisAndVotesHold() {
        String proposalId = Hall.positionProposal(INQUIRY);
        observer.context().group().capability(VoteClient.class).propose(proposalId,
                "ticker=" + TICKER + ";inquiry=" + INQUIRY + ";findings=6;sentiment=0.10",
                Hall.POSITIONS, Hall.QUORUM, Lease.of(Duration.ofMinutes(30)));
        Template<Thesis> mine = Template.of(Thesis.class).where("inquiryId", eq(INQUIRY))
                .where("author", eq(Hall.ANALYST_CLAUDE));
        assertThat(Await.until(WAIT, () -> !space(Hall.KNOWLEDGE).readAll(mine, 5).isEmpty())).isTrue();
        Thesis thesis = space(Hall.KNOWLEDGE).readAll(mine, 5).get(0);
        assertThat(thesis.position()).isEqualTo(Hall.HOLD);          // ACME: two risk factors, IV under 60 percent
        assertThat(thesis.ticker()).isEqualTo(TICKER);
        assertThat(thesis.rationale()).contains("risk factors");
        assertThat(thesis.citations()).isNotEmpty();
        // The ballot itself is counted by the vote capability; one voter of a quorum of three.
        VoteClient votes = observer.context().group().capability(VoteClient.class);
        assertThat(Await.until(WAIT, () -> votes.tally(proposalId).getOrDefault(Hall.HOLD, 0) >= 1)).isTrue();
        // No other desk in this test: the desk timed out and the peer carried on.
        Desk.Former former = peer.getBean(Desk.Former.class);
        assertThat(Await.until(Duration.ofSeconds(10), former::timedOut)).isTrue();
        assertThat(former.executorBound()).isFalse();
    }

    @Test
    @Order(5)
    void theCommonRoomServesTheScriptedModel() {
        // The model side of CONTRACT.md section 3: the peer serves claude-opus-4-6 to the fleet, and every
        // service above made its one model call (entity, digest, report, deck, thesis) through the same bean.
        assertThat(peer.getBean(ModelServer.class).isRunning()).isTrue();
        assertThat(peer.getBean(ModelCatalog.class).models()).containsExactly(Hall.MODEL_CLAUDE);
        assertThat(peer.getBean(ChatModel.class)).isInstanceOf(ScriptedModel.class);
        assertThat(peer.getBean(ScriptedModel.class).calls()).isGreaterThanOrEqualTo(5);
    }

    private static Map<String, Object> observerProperties(int port) {
        Map<String, Object> p = new HashMap<>();
        p.put("agentspaces.bind", "127.0.0.1:" + port);
        p.put("agentspaces.tick-millis", "250");
        p.put("agentspaces.security.profile", "dev-local");
        p.put("agentspaces.groups[0].name", Hall.GROUP);
        p.put("agentspaces.groups[0].founding", Hall.FOUNDING);
        p.put("agentspaces.content.enabled", "true");
        p.put("agentspaces.content.piece-size", Integer.toString(Hall.SWARM_PIECE_SIZE));
        p.put("agentspaces.content.store.backends[0]", "memory");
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

    private static int freePort() {
        try (ServerSocket socket = new ServerSocket(0, 50, java.net.InetAddress.getLoopbackAddress())) {
            return socket.getLocalPort();
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }
}
