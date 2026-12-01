package ai.badmonkey.agentspaces.superfriends.search;

import ai.badmonkey.agentspaces.api.ad.AgentCard;
import ai.badmonkey.agentspaces.api.space.Lease;
import ai.badmonkey.agentspaces.api.space.Space;
import ai.badmonkey.agentspaces.api.space.Template;
import ai.badmonkey.agentspaces.discovery.DiscoveryService;
import ai.badmonkey.agentspaces.runtime.FleetRuntime;
import ai.badmonkey.agentspaces.runtime.PropertiesLoader;
import ai.badmonkey.agentspaces.superfriends.common.Await;
import ai.badmonkey.agentspaces.superfriends.common.Fixtures;
import ai.badmonkey.agentspaces.superfriends.common.Tags;
import ai.badmonkey.agentspaces.superfriends.wire.Finding;
import ai.badmonkey.agentspaces.superfriends.wire.Hall;
import ai.badmonkey.agentspaces.superfriends.wire.Ref;
import ai.badmonkey.agentspaces.superfriends.wire.ServiceDone;
import ai.badmonkey.agentspaces.superfriends.wire.Source;
import ai.badmonkey.agentspaces.superfriends.wire.WebSearchRequest;
import org.junit.jupiter.api.Test;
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

/**
 * Level 0 (CONTRACT.md section 10): an observer runtime founds the fleet on a free port with the
 * twelve spaces; the search peer starts in the same JVM seeded from it. The observer sees the
 * web-search card, writes a request, and reads the ServiceDone and the two tagged findings back.
 */
class SearchPeerTest {

    private static int freePort() {
        try (ServerSocket socket = new ServerSocket(0, 50, java.net.InetAddress.getLoopbackAddress())) {
            return socket.getLocalPort();
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    /** The observer: the fleet's founder in this test, with the twelve spaces in the contract's order. */
    private static Map<String, Object> observer(int port) {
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

    /**
     * The card names the schema it consumes as the record's class name with a schema version
     * ({@code ...WebSearchRequest#v1}), so a lookup by request type matches the name before the hash.
     */
    static boolean consumes(AgentCard card, Class<?> requestType) {
        String name = requestType.getName();
        return card.consumes().stream().anyMatch(s -> s.equals(name) || s.startsWith(name + "#"));
    }

    private static List<AgentCard> webSearchCards(DiscoveryService discovery) {
        return discovery.find(AgentCard.class, c -> consumes(c, WebSearchRequest.class));
    }

    private static boolean cardVisible(DiscoveryService discovery) {
        return !webSearchCards(discovery).isEmpty();
    }

    @Test
    @Timeout(180)
    void theNewcomerIsSeenTakesARequestAndWritesTaggedWebFindings() {
        int observerPort = freePort();
        int searchPort = freePort();
        try (FleetRuntime observer = FleetRuntime.start(PropertiesLoader.flat(observer(observerPort)))) {
            DiscoveryService discovery = observer.context(Hall.GROUP).group().discovery();
            Space tasks = observer.context(Hall.GROUP).group().space(Hall.TASKS);
            Space knowledge = observer.context(Hall.GROUP).group().space(Hall.KNOWLEDGE);
            assertThat(cardVisible(discovery)).as("no web-search before the newcomer joins").isFalse();

            SearchPeer peer = SearchPeer.start("127.0.0.1:" + searchPort, "127.0.0.1:" + observerPort,
                    new FixtureSearcher());
            try {
                // 1. The card: consumes WebSearchRequest, which is how the chair lists the service.
                assertThat(Await.until(Duration.ofSeconds(60), () -> cardVisible(discovery)))
                        .as("the observer sees the web-search card").isTrue();
                AgentCard card = webSearchCards(discovery).get(0);
                assertThat(card.agent().localName()).isEqualTo(WebSearch.SERVICE);
                assertThat(card.produces()).anyMatch(s -> s.startsWith(ServiceDone.class.getName()));
                assertThat(card.description()).isEqualTo("Searches the web for a company or ticker");

                // 2. A request from the observer, tagged as every hall write is.
                WebSearchRequest request = new WebSearchRequest("INQ-T1", "ACME", "ACME news");
                tasks.write(request, Lease.of(Duration.ofHours(1)), Tags.of("INQ-T1", "ACME", WebSearch.SERVICE));

                // 3. Exactly one ServiceDone into knowledge, counting the findings.
                Template<ServiceDone> done = Template.of(ServiceDone.class).where("inquiryId", eq("INQ-T1"));
                assertThat(Await.until(Duration.ofSeconds(60), () -> !knowledge.readAll(done, 10).isEmpty()))
                        .as("the ServiceDone lands in knowledge").isTrue();
                List<Space.Entry<ServiceDone>> doneEntries = knowledge.readAllEntries(done, 10);
                assertThat(doneEntries).hasSize(1);
                ServiceDone result = doneEntries.get(0).value();
                assertThat(result.service()).isEqualTo(WebSearch.SERVICE);
                assertThat(result.ticker()).isEqualTo("ACME");
                assertThat(result.findings()).isEqualTo(2);
                assertThat(doneEntries.get(0).tags())
                        .containsEntry(Hall.TAG_INQUIRY, "INQ-T1")
                        .containsEntry(Hall.TAG_TICKER, "ACME")
                        .containsEntry(Hall.TAG_SERVICE, WebSearch.SERVICE);

                // 4. Two web findings tagged inquiry=INQ-T1, one per fixture web result, sourced by URL.
                Template<Finding> web = Template.of(Finding.class).whereTag(Hall.TAG_INQUIRY, eq("INQ-T1"));
                assertThat(Await.until(Duration.ofSeconds(30), () -> knowledge.readAll(web, 50).size() >= 2))
                        .as("both findings replicate to the observer").isTrue();
                List<Space.Entry<Finding>> findings = knowledge.readAllEntries(web, 50);
                assertThat(findings).hasSize(2);
                List<String> fixtureUrls = Fixtures.of("ACME").web().stream().map(w -> w.url()).toList();
                assertThat(findings).allSatisfy(entry -> {
                    Finding f = entry.value();
                    assertThat(f.kind()).isEqualTo(WebSearch.KIND);
                    assertThat(f.service()).isEqualTo(WebSearch.SERVICE);
                    assertThat(f.inquiryId()).isEqualTo("INQ-T1");
                    assertThat(f.about()).contains(Ref.ticker("ACME"), Ref.company("ACME Robotics"));
                    assertThat(f.sources()).hasSize(1);
                    assertThat(entry.tags())
                            .containsEntry(Hall.TAG_INQUIRY, "INQ-T1")
                            .containsEntry(Hall.TAG_TICKER, "ACME")
                            .containsEntry(Hall.TAG_SERVICE, WebSearch.SERVICE);
                });
                assertThat(findings.stream().map(e -> e.value().sources().get(0)).map(Source::url).toList())
                        .containsExactlyInAnyOrderElementsOf(fixtureUrls);

                // 5. The request is gone from tasks: taken and completed, not left for another peer.
                assertThat(Await.until(Duration.ofSeconds(10),
                        () -> tasks.readAll(Template.of(WebSearchRequest.class), 10).isEmpty()))
                        .as("the taken request is no longer readable").isTrue();

                // The card lapses by its TTL once the peer stops refreshing it; the binder stamps
                // fifteen minutes (AgentBinder) and the runtime refreshes every five, and a closing
                // peer publishes no revocation. Waiting that out is outside this test's budget, so
                // the lapse itself is not asserted; the TTL the planner will wait for is.
                assertThat(card.ttl()).isLessThanOrEqualTo(Duration.ofMinutes(15));
            } finally {
                peer.close();
            }
            assertThat(peer.runtime().isRunning()).isFalse();
        }
    }

    @Test
    void settingsOverrideTheYamlAndTheDefaultsStand() {
        var defaults = SearchPeer.properties(null, null);
        assertThat(defaults.getBind()).isEqualTo("127.0.0.1:7805");
        assertThat(defaults.getTickMillis()).isEqualTo(250);
        assertThat(defaults.getSecurity().getProfile()).isEqualTo("dev-local");
        assertThat(defaults.getGroups()).hasSize(1);
        assertThat(defaults.getGroups().get(0).getName()).isEqualTo(Hall.GROUP);
        assertThat(defaults.getGroups().get(0).getFounding()).isEqualTo(Hall.FOUNDING);
        assertThat(defaults.getGroups().get(0).getSeeds()).containsExactly("127.0.0.1:7801");
        assertThat(defaults.getGroups().get(0).getSpaces()).extracting("name")
                .containsExactlyElementsOf(Hall.SPACES);
        assertThat(defaults.getGroups().get(0).getSpaces()).allSatisfy(s -> {
            if (Hall.TASKS.equals(s.getName())) {
                assertThat(s.getStrategy()).isEqualTo("AUCTION");       // the services bid for tasks
                assertThat(s.getSettleWindowMillis()).isEqualTo(1000);  // and every bid must arrive in the window
            } else {
                assertThat(s.getSettleWindowMillis()).isEqualTo(200);
            }
        });

        var overridden = SearchPeer.properties("127.0.0.1:9905", "127.0.0.1:9901, 127.0.0.1:9902");
        assertThat(overridden.getBind()).isEqualTo("127.0.0.1:9905");
        assertThat(overridden.getGroups().get(0).getSeeds()).containsExactly("127.0.0.1:9901", "127.0.0.1:9902");

        System.setProperty(SearchPeer.BIND, "127.0.0.1:9999");
        try {
            assertThat(SearchPeer.setting(SearchPeer.BIND, "x")).isEqualTo("127.0.0.1:9999");
        } finally {
            System.clearProperty(SearchPeer.BIND);
        }
        assertThat(SearchPeer.setting("SUPERFRIENDS_NO_SUCH_SETTING", "fallback")).isEqualTo("fallback");
        assertThat(Searcher.fromEnvironment()).as("level 0 without the MCP url").isInstanceOf(FixtureSearcher.class);
    }
}
