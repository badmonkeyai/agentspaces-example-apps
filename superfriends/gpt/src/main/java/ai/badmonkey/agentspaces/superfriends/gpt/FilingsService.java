package ai.badmonkey.agentspaces.superfriends.gpt;

import ai.badmonkey.agentspaces.agent.Tagged;
import ai.badmonkey.agentspaces.agent.annotation.SpaceRef;
import ai.badmonkey.agentspaces.agent.annotation.SpaceTake;
import ai.badmonkey.agentspaces.api.space.Space;
import ai.badmonkey.agentspaces.spring.SpaceAgent;
import ai.badmonkey.agentspaces.agent.annotation.BidFunction;
import ai.badmonkey.agentspaces.superfriends.common.Bids;
import ai.badmonkey.agentspaces.superfriends.common.Assets;
import ai.badmonkey.agentspaces.superfriends.common.Fixture;
import ai.badmonkey.agentspaces.superfriends.common.Fixtures;
import ai.badmonkey.agentspaces.superfriends.common.Leases;
import ai.badmonkey.agentspaces.superfriends.common.Recall;
import ai.badmonkey.agentspaces.superfriends.common.Refs;
import ai.badmonkey.agentspaces.superfriends.common.Tags;
import ai.badmonkey.agentspaces.superfriends.wire.FilingsRequest;
import ai.badmonkey.agentspaces.superfriends.wire.Finding;
import ai.badmonkey.agentspaces.superfriends.wire.Hall;
import ai.badmonkey.agentspaces.superfriends.wire.Ref;
import ai.badmonkey.agentspaces.superfriends.wire.Relation;
import ai.badmonkey.agentspaces.superfriends.wire.ServiceDone;
import ai.badmonkey.agentspaces.superfriends.wire.Source;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Stream;

/**
 * The filings service (CONTRACT.md section 5): one {@code Finding(kind=filing)} per fixture
 * filing and the officer relations (ceo, cfo, chair) the filings establish, then one
 * {@link ServiceDone} as the take's result into {@code knowledge}. Each finding cites the EDGAR
 * URL and, when the filing room published it, the filing's file in the content swarm.
 */
@SpaceAgent(name = "filings", description = "Reads EDGAR filings (10-K, 10-Q, 8-K) for a ticker into findings and officer relations",
        goals = {"filings"})
public class FilingsService {
    /** The one bid function of the gpt peer on the AUCTION tasks space (CONTRACT.md section 5). */
    @BidFunction(space = Hall.TASKS)
    public double bid(Object request) {
        return Bids.bid("gpt", request);
    }


    private static final Logger log = LoggerFactory.getLogger(FilingsService.class);
    private static final Set<String> OFFICER_PREDICATES = Set.of("ceo", "cfo", "chair");
    static final String NAME = "filings";

    private final HallModel model;
    private final Assets assets;
    private final FilingRoom room;

    @SpaceRef(Hall.KNOWLEDGE)
    Space knowledge;

    public FilingsService(HallModel model, Assets assets, FilingRoom room) {
        this.model = model;
        this.assets = assets;
        this.room = room;
    }

    @SpaceTake(space = Hall.TASKS, lease = "5m", pollTimeout = "300ms", resultSpace = Hall.KNOWLEDGE,
            resultLease = "30d", description = "Filing excerpts as findings with EDGAR URLs, plus officer relations")
    public Tagged<ServiceDone> filings(FilingsRequest request) {
        String ticker = request.ticker();
        Fixture f = Fixtures.of(ticker);
        Map<String, String> tags = Tags.of(request.inquiryId(), ticker, NAME);
        Instant now = Instant.now();

        String context = Recall.context(assets, ticker, null);
        String summary = model.ask("summarize", ticker, request.inquiryId(), context,
                "Summarize what the " + request.form() + " filings say about " + ticker + ".");
        log.info("filings {} {}: {}", request.inquiryId(), ticker, summary);

        int count = 0;
        for (Fixture.Filing filing : f.filings()) {
            Finding finding = new Finding(request.inquiryId(), NAME, ticker, "filing",
                    filing.section() + ": " + filing.excerpt(),
                    List.of(Ref.ticker(ticker), Ref.company(f.company())),
                    sources(filing), 0.9, now);
            knowledge.write(finding, Leases.KNOWLEDGE, tags);
            count++;
        }
        for (Fixture.RelationRow row : f.relations()) {
            if (!OFFICER_PREDICATES.contains(row.predicate())) {
                continue;
            }
            // Each relation cites the filing that names the officer; entity-lookup carries an officer no filing names.
            List<Fixture.Filing> filings = filingsFor(f, row);
            if (filings.isEmpty()) {
                continue;
            }
            List<Source> sources = filings.stream().flatMap(x -> sources(x).stream()).toList();
            knowledge.write(new Relation(request.inquiryId(), NAME, Refs.parse(row.subject()), row.predicate(),
                    Refs.parse(row.object()), sources, 0.9, now), Leases.KNOWLEDGE, tags);
        }
        return Tagged.of(new ServiceDone(request.inquiryId(), ticker, NAME, count, Instant.now()), tags);
    }

    /**
     * The filings a relation cites: those whose excerpt names the person on either end. Citing every
     * filing put the first one (a 10-K item) first, so the graph peer cited the 8-K's new chair to the 10-K.
     */
    static List<Fixture.Filing> filingsFor(Fixture f, Fixture.RelationRow row) {
        List<String> people = Stream.of(row.subject(), row.object())
                .filter(end -> end.startsWith("person:")).map(end -> end.substring("person:".length())).toList();
        return f.filings().stream().filter(x -> people.stream().anyMatch(x.excerpt()::contains)).toList();
    }

    /** The EDGAR URL, then the filing's file in the swarm when the room holds one. */
    private List<Source> sources(Fixture.Filing filing) {
        Source edgar = Source.url(filing.url(), filing.title());
        return room.file(filing.url()).map(m -> List.of(edgar, Source.swarm(m.root(), m.name()))).orElse(List.of(edgar));
    }
}
