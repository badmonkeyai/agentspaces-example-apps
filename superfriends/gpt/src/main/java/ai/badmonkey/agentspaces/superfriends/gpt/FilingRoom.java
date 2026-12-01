package ai.badmonkey.agentspaces.superfriends.gpt;

import ai.badmonkey.agentspaces.agent.AgentSpaces;
import ai.badmonkey.agentspaces.agent.content.Manifest;
import ai.badmonkey.agentspaces.content.Content;
import ai.badmonkey.agentspaces.superfriends.common.FilingDocuments;
import ai.badmonkey.agentspaces.superfriends.common.Fixture;
import ai.badmonkey.agentspaces.superfriends.common.Fixtures;
import ai.badmonkey.agentspaces.superfriends.common.Swarm;
import ai.badmonkey.agentspaces.superfriends.wire.Hall;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;

/**
 * The filing room (CONTRACT.md section 12): when the peer is up, it publishes every fixture filing
 * as a file in the content swarm, one signed manifest per document with {@code kind=filing} and
 * the ticker, form, section and EDGAR URL as attrs. The filings service cites these files, and
 * claude's document-digest fetches them; once claude holds a file, it serves it too, so the file
 * stays available when this peer leaves.
 */
@Component
public class FilingRoom {

    private static final Logger log = LoggerFactory.getLogger(FilingRoom.class);

    private final AgentSpaces spaces;
    private final Map<String, Manifest> byUrl = new ConcurrentHashMap<>();

    public FilingRoom(AgentSpaces spaces) {
        this.spaces = spaces;
    }

    @EventListener(ApplicationReadyEvent.class)
    public void publish() {
        Optional<Content> content = Swarm.of(spaces.group(Hall.GROUP));
        if (content.isEmpty()) {
            log.info("filing room: no content swarm on this peer (agentspaces.content.enabled), filings stay inline");
            return;
        }
        for (String ticker : Fixtures.TICKERS) {
            Fixture fixture = Fixtures.of(ticker);
            for (Fixture.Filing filing : fixture.filings()) {
                Map<String, String> attrs = new LinkedHashMap<>();
                attrs.put("kind", Hall.ARTIFACT_FILING);
                attrs.put("ticker", ticker);
                attrs.put("form", filing.form());
                attrs.put("section", filing.section());
                attrs.put("url", filing.url());
                attrs.put("publisher", GptConfig.PEER);
                Manifest m = content.get().publish(FilingDocuments.document(fixture, filing),
                        Swarm.options(FilingDocuments.name(fixture, filing), FilingDocuments.MEDIA_TYPE, attrs));
                byUrl.put(filing.url(), m);
                log.info("filing room: published {} as {} ({} bytes, {} pieces)", m.name(), m.root(), m.size(), m.pieces());
            }
        }
    }

    /** The published file behind a filing's EDGAR URL. */
    public Optional<Manifest> file(String url) {
        return Optional.ofNullable(byUrl.get(url));
    }
}
