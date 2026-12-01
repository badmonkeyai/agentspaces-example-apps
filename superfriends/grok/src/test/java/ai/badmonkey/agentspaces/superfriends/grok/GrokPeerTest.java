package ai.badmonkey.agentspaces.superfriends.grok;

import ai.badmonkey.agentspaces.agent.capability.VoteClient;
import ai.badmonkey.agentspaces.api.space.Lease;
import ai.badmonkey.agentspaces.api.space.Space;
import ai.badmonkey.agentspaces.api.space.Template;
import ai.badmonkey.agentspaces.langchain4j.LangChain4jFleet;
import ai.badmonkey.agentspaces.langchain4j.LangChain4jSettings;
import ai.badmonkey.agentspaces.runtime.FleetRuntime;
import ai.badmonkey.agentspaces.runtime.PropertiesLoader;
import ai.badmonkey.agentspaces.superfriends.common.Await;
import ai.badmonkey.agentspaces.superfriends.common.Scripted;
import ai.badmonkey.agentspaces.superfriends.common.Tags;
import ai.badmonkey.agentspaces.superfriends.wire.Finding;
import ai.badmonkey.agentspaces.superfriends.wire.Hall;
import ai.badmonkey.agentspaces.superfriends.wire.Ref;
import ai.badmonkey.agentspaces.superfriends.wire.SentimentScore;
import ai.badmonkey.agentspaces.superfriends.wire.ServiceDone;
import ai.badmonkey.agentspaces.superfriends.wire.SocialSentimentRequest;
import ai.badmonkey.agentspaces.superfriends.wire.Thesis;
import ai.badmonkey.agentspaces.superfriends.wire.XSearchRequest;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.MethodOrderer;
import org.junit.jupiter.api.Order;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestMethodOrder;
import org.junit.jupiter.api.Timeout;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.net.ServerSocket;
import java.time.Duration;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static ai.badmonkey.agentspaces.api.space.Matchers.eq;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;

/**
 * The peer at level 0 beside an observer (CONTRACT.md section 10): a plain FleetRuntime founded on
 * a free port with the twelve spaces, which the grok peer seeds from through the
 * {@code SUPERFRIENDS_BIND} and {@code SUPERFRIENDS_SEEDS} system properties. The observer writes
 * requests, proposes the motion, reads the spaces, and calls grok-4 through the fleet.
 */
@TestMethodOrder(MethodOrderer.OrderAnnotation.class)
class GrokPeerTest {

    private static final Duration WAIT = Duration.ofSeconds(60);
    private static final Lease HOUR = Lease.of(Duration.ofHours(1));
    private static final String INQUIRY = "INQ-T1";
    private static final String TICKER = "ACME";

    private static FleetRuntime observer;
    private static GrokPeer grok;
    private static String grokBind;

    @BeforeAll
    static void startObserverAndGrok() {
        int observerPort = freePort();
        int grokPort = freePort();
        observer = FleetRuntime.start(PropertiesLoader.flat(observerProps(observerPort)));
        grokBind = "127.0.0.1:" + grokPort;
        System.setProperty(GrokConfig.BIND, grokBind);
        System.setProperty(GrokConfig.SEEDS, "127.0.0.1:" + observerPort);
        grok = GrokPeer.start();
        assertThat(Await.until(WAIT, () -> sees(observer, grok.runtime()) && sees(grok.runtime(), observer)))
                .as("observer and grok are members of each other's view").isTrue();
    }

    @AfterAll
    static void stopBoth() {
        System.clearProperty(GrokConfig.BIND);
        System.clearProperty(GrokConfig.SEEDS);
        if (grok != null) {
            grok.close();
        }
        if (observer != null) {
            observer.close();
        }
    }

    /** The observer: the fleet's settings from CONTRACT.md section 2, founded on a free port, no seeds. */
    private static Map<String, Object> observerProps(int port) {
        Map<String, Object> p = new HashMap<>();
        p.put("agentspaces.bind", "127.0.0.1:" + port);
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

    private static int freePort() {
        try (ServerSocket socket = new ServerSocket(0, 50, java.net.InetAddress.getLoopbackAddress())) {
            return socket.getLocalPort();
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    private static boolean sees(FleetRuntime self, FleetRuntime other) {
        return self.context().group().runtime().membership().member(other.identity().peerId()).isPresent();
    }

    private static Space space(String name) {
        return observer.context().group().space(name);
    }

    @Test
    @Order(1)
    @Timeout(120)
    void thePeerBindsWhereTheSystemPropertiesSay() {
        assertThat(grok.config().bind()).isEqualTo(grokBind);
        assertThat(grok.config().seeds()).containsExactly("127.0.0.1:" + observer.properties().getBind().split(":")[1]);
        assertThat(grok.servedModel()).isEqualTo(Hall.MODEL_GROK);
        assertThat(grok.live()).as("level 0: no XAI_API_KEY, scripted model").isFalse();
    }

    @Test
    @Order(2)
    @Timeout(120)
    void xSearchWritesOnePostFindingPerFixturePostAndOneServiceDone() {
        Space tasks = space(Hall.TASKS);
        Space knowledge = space(Hall.KNOWLEDGE);
        tasks.write(new XSearchRequest(INQUIRY, TICKER, "$" + TICKER), HOUR, Tags.of(INQUIRY, TICKER, XSearch.NAME));

        Template<ServiceDone> done = Template.of(ServiceDone.class)
                .where("inquiryId", eq(INQUIRY)).where("service", eq(XSearch.NAME));
        assertThat(Await.until(WAIT, () -> !knowledge.readAll(done, 10).isEmpty())).as("one ServiceDone").isTrue();
        List<ServiceDone> dones = knowledge.readAll(done, 10);
        assertThat(dones).hasSize(1);
        assertThat(dones.get(0).findings()).isEqualTo(5);
        assertThat(dones.get(0).ticker()).isEqualTo(TICKER);

        Template<Finding> posts = Template.of(Finding.class)
                .whereTag(Hall.TAG_INQUIRY, eq(INQUIRY)).where("service", eq(XSearch.NAME));
        assertThat(Await.until(WAIT, () -> knowledge.readAllEntries(posts, 100).size() == 5))
                .as("five findings tagged inquiry=" + INQUIRY).isTrue();
        List<Space.Entry<Finding>> entries = knowledge.readAllEntries(posts, 100);
        assertThat(entries).hasSize(5).allSatisfy(entry -> {
            assertThat(entry.tags()).containsEntry(Hall.TAG_INQUIRY, INQUIRY)
                    .containsEntry(Hall.TAG_TICKER, TICKER).containsEntry(Hall.TAG_SERVICE, XSearch.NAME);
            Finding f = entry.value();
            assertThat(f.kind()).isEqualTo("post");
            assertThat(f.about()).contains(Ref.ticker(TICKER));
            assertThat(f.sources()).isNotEmpty();
            assertThat(f.sources().get(0).url()).startsWith("https://");
        });
        assertThat(knowledge.readAll(done, 10)).as("still exactly one ServiceDone").hasSize(1);
    }

    @Test
    @Order(3)
    @Timeout(120)
    void socialSentimentWritesAScoreToSignals() {
        Space tasks = space(Hall.TASKS);
        Space signals = space(Hall.SIGNALS);
        Space knowledge = space(Hall.KNOWLEDGE);
        tasks.write(new SocialSentimentRequest(INQUIRY, TICKER), HOUR, Tags.of(INQUIRY, TICKER, SocialSentiment.NAME));

        Template<SentimentScore> scored = Template.of(SentimentScore.class).where("inquiryId", eq(INQUIRY));
        assertThat(Await.until(WAIT, () -> !signals.readAll(scored, 10).isEmpty())).as("a SentimentScore").isTrue();
        List<SentimentScore> scores = signals.readAll(scored, 10);
        assertThat(scores).hasSize(1);
        SentimentScore score = scores.get(0);
        assertThat(score.service()).isEqualTo(SocialSentiment.NAME);
        assertThat(score.ticker()).isEqualTo(TICKER);
        assertThat(score.score()).isBetween(-1.0, 1.0).isCloseTo(0.32, within(0.01));   // the fixture's average
        assertThat(score.sample()).isEqualTo(5);

        Template<ServiceDone> done = Template.of(ServiceDone.class)
                .where("inquiryId", eq(INQUIRY)).where("service", eq(SocialSentiment.NAME));
        assertThat(Await.until(WAIT, () -> !knowledge.readAll(done, 10).isEmpty())).isTrue();
        assertThat(knowledge.readAll(done, 10)).singleElement().satisfies(d -> assertThat(d.findings()).isEqualTo(1));
    }

    @Test
    @Order(4)
    @Timeout(120)
    void analystGrokCastsABuyBallotAndWritesItsThesis() {
        VoteClient votes = observer.context().group().capability(VoteClient.class);
        String proposalId = Hall.positionProposal(INQUIRY);
        votes.propose(proposalId, "ticker=" + TICKER + ";inquiry=" + INQUIRY + ";findings=5;sentiment=0.4",
                Hall.POSITIONS, Hall.QUORUM, Lease.of(Duration.ofMinutes(30)));

        Space knowledge = space(Hall.KNOWLEDGE);
        Template<Thesis> theses = Template.of(Thesis.class)
                .where("inquiryId", eq(INQUIRY)).where("author", eq(Hall.ANALYST_GROK));
        assertThat(Await.until(WAIT, () -> !knowledge.readAll(theses, 10).isEmpty())).as("a Thesis").isTrue();
        Thesis thesis = knowledge.readAll(theses, 10).get(0);
        assertThat(thesis.position()).isEqualTo(Hall.BUY);          // ACME's street sentiment is 0.32 > 0.25
        assertThat(thesis.ticker()).isEqualTo(TICKER);
        assertThat(thesis.rationale()).contains("Street sentiment");
        assertThat(thesis.conviction()).isCloseTo(0.7, within(0.001));
        assertThat(thesis.citations()).as("cites the post URLs it read").isNotEmpty();

        assertThat(Await.until(WAIT, () -> votes.tally(proposalId).getOrDefault(Hall.BUY, 0) >= 1))
                .as("the ballot shows in the tally").isTrue();
        assertThat(votes.tally(proposalId)).containsEntry(Hall.BUY, 1);
    }

    @Test
    @Order(5)
    @Timeout(120)
    void theObserverCallsGrok4ThroughTheFleetModelService() {
        LangChain4jFleet client = LangChain4jFleet.builder(observer)
                .modelClient(LangChain4jSettings.ModelClient.of(Hall.MODEL_GROK).withTimeout(Duration.ofSeconds(60)))
                .build();
        String question = "What is the street saying about " + TICKER + "?";
        String answer = client.chatModel().chat(question);
        assertThat(answer).isEqualTo(Scripted.answer("grok", question)).startsWith("(grok) ");
    }
}
