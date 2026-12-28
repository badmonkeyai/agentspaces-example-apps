package ai.badmonkey.agentspaces.superfriends.claude;

import ai.badmonkey.agentspaces.agent.Tagged;
import ai.badmonkey.agentspaces.agent.content.Manifest;
import ai.badmonkey.agentspaces.agent.annotation.SpaceTake;
import ai.badmonkey.agentspaces.content.Content;
import ai.badmonkey.agentspaces.micronaut.SpaceAgent;
import ai.badmonkey.agentspaces.superfriends.common.Await;
import ai.badmonkey.agentspaces.superfriends.common.FilingDocuments;
import ai.badmonkey.agentspaces.superfriends.common.Fixture;
import ai.badmonkey.agentspaces.superfriends.common.Fixtures;
import ai.badmonkey.agentspaces.superfriends.common.Json;
import ai.badmonkey.agentspaces.superfriends.common.Swarm;
import ai.badmonkey.agentspaces.superfriends.common.Tags;
import ai.badmonkey.agentspaces.superfriends.wire.DocumentDigestRequest;
import ai.badmonkey.agentspaces.superfriends.wire.Finding;
import ai.badmonkey.agentspaces.superfriends.wire.Hall;
import ai.badmonkey.agentspaces.superfriends.wire.Ref;
import ai.badmonkey.agentspaces.superfriends.wire.ServiceDone;
import ai.badmonkey.agentspaces.superfriends.wire.Source;
import com.fasterxml.jackson.databind.JsonNode;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * The {@code document-digest} service: reads the ticker's filings into claims, one {@link Finding}
 * of kind {@code digest} per claim the model returns ({@code {"claims":[{"claim","source"}]}}),
 * then the {@link ServiceDone}. The filings are files in the content swarm (CONTRACT.md section
 * 12): the service finds them by their {@code kind} and {@code ticker} attrs, fetches each from
 * every holder, and digests the narrative; a claim whose source is a filing's URL also cites the
 * file. Once fetched, this peer holds the file and serves it to the rest of the fleet. With no
 * files in the swarm, the fixture's excerpts stand in for the documents, as at level 0 before.
 */
@SpaceAgent(name = DocumentDigest.SERVICE, description = "Reads a long document or transcript into sourced claims", goals = {"document-digest"})
public class DocumentDigest {

    public static final String SERVICE = "document-digest";
    private static final Logger LOG = LoggerFactory.getLogger(DocumentDigest.class);
    /** How long to wait for the filing room's manifests to replicate here. */
    private static final Duration FILES_WAIT = Duration.ofSeconds(5);
    private static final Duration FETCH_WAIT = Duration.ofSeconds(60);

    private final Librarian librarian;

    public DocumentDigest(Librarian librarian) {
        this.librarian = librarian;
    }

    @SpaceTake(space = Hall.TASKS, lease = "5m", pollTimeout = "300ms",
               resultSpace = Hall.KNOWLEDGE, resultLease = "30d",
               description = "Claims digested from a document about the ticker, each with its source")
    public Tagged<ServiceDone> digest(DocumentDigestRequest request) {
        String inquiryId = request.inquiryId();
        String ticker = request.ticker();
        Fixture fixture = Fixtures.of(ticker);
        StringBuilder document = new StringBuilder("Document: ").append(request.document()).append('\n');
        Map<String, Manifest> filesByUrl = readFiles(ticker, fixture.filings().size(), document);
        if (filesByUrl.isEmpty()) {
            for (Fixture.Filing filing : fixture.filings()) {
                document.append(filing.form()).append(' ').append(filing.section()).append(" (").append(filing.url())
                        .append("): ").append(filing.excerpt()).append('\n');
            }
        }
        String answer = librarian.ask("digest", ticker, null,
                "Digest this document about " + fixture.company() + " (" + ticker + ") into claims as JSON"
                        + " {\"claims\":[{\"claim\",\"source\"}]}.\n" + document);
        JsonNode claims = Json.object(answer).path("claims");
        Instant now = Instant.now();
        List<Ref> about = List.of(Ref.ticker(ticker), Ref.company(fixture.company()));
        int count = 0;
        for (JsonNode node : claims) {
            String claim = Json.text(node, "claim", "").strip();
            if (claim.isEmpty()) {
                continue;
            }
            String source = Json.text(node, "source", "");
            List<Source> sources = new ArrayList<>(List.of(source(source, request.document(), fixture)));
            Optional.ofNullable(filesByUrl.get(source)).ifPresent(m -> sources.add(Source.swarm(m.root(), m.name())));
            librarian.writeKnowledge(new Finding(inquiryId, SERVICE, ticker, "digest", claim, about, sources, 0.8, now),
                    inquiryId, ticker, SERVICE);
            count++;
        }
        LOG.info("document-digest {} {}: {} claims from {} files in the swarm", inquiryId, ticker, count, filesByUrl.size());
        return Tagged.of(new ServiceDone(inquiryId, ticker, SERVICE, count, Instant.now()), Tags.of(inquiryId, ticker, SERVICE));
    }

    /**
     * The source a claim cites: its URL, titled with the fixture filing's own title ({@code 8-K Item 5.02})
     * when the URL is one of the ticker's filings, else with the requested document's name.
     */
    static Source source(String url, String document, Fixture fixture) {
        if (url.isBlank()) {
            return Source.url("fixture://" + fixture.ticker() + "/" + document, document);
        }
        return Source.url(url, fixture.filing(url).map(Fixture.Filing::title).orElse(document));
    }

    /**
     * Fetches the ticker's filings from the swarm and appends each narrative to the document;
     * returns the files read, by the EDGAR URL in their attrs.
     */
    private Map<String, Manifest> readFiles(String ticker, int expected, StringBuilder document) {
        Map<String, Manifest> read = new HashMap<>();
        Optional<Content> swarm = librarian.swarm();
        if (swarm.isEmpty()) {
            return read;
        }
        Content content = swarm.get();
        Await.until(FILES_WAIT, () -> Swarm.filings(content, ticker).size() >= expected);
        for (Manifest m : Swarm.filings(content, ticker)) {
            Optional<byte[]> bytes = Swarm.read(content, m.root(), FETCH_WAIT);
            if (bytes.isEmpty()) {
                LOG.warn("document-digest: {} ({}) did not arrive within {}", m.name(), m.root(), FETCH_WAIT);
                continue;
            }
            document.append("\nFile: ").append(m.name()).append(" (").append(Swarm.uri(m.root())).append(")\n")
                    .append(FilingDocuments.narrative(bytes.get())).append('\n');
            read.put(m.attrs().getOrDefault("url", m.root()), m);
        }
        return read;
    }
}
