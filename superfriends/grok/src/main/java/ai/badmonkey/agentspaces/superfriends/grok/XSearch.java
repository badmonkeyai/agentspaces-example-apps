package ai.badmonkey.agentspaces.superfriends.grok;

import ai.badmonkey.agentspaces.agent.Tagged;
import ai.badmonkey.agentspaces.agent.annotation.AgentSpec;
import ai.badmonkey.agentspaces.agent.annotation.BidFunction;
import ai.badmonkey.agentspaces.superfriends.common.Bids;
import ai.badmonkey.agentspaces.agent.annotation.SpaceRef;
import ai.badmonkey.agentspaces.agent.annotation.SpaceTake;
import ai.badmonkey.agentspaces.api.space.Space;
import ai.badmonkey.agentspaces.superfriends.common.Fixture;
import ai.badmonkey.agentspaces.superfriends.common.Fixtures;
import ai.badmonkey.agentspaces.superfriends.common.Leases;
import ai.badmonkey.agentspaces.superfriends.common.Tags;
import ai.badmonkey.agentspaces.superfriends.wire.Finding;
import ai.badmonkey.agentspaces.superfriends.wire.Hall;
import ai.badmonkey.agentspaces.superfriends.wire.Ref;
import ai.badmonkey.agentspaces.superfriends.wire.ServiceDone;
import ai.badmonkey.agentspaces.superfriends.wire.Source;
import ai.badmonkey.agentspaces.superfriends.wire.XSearchRequest;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.IOException;
import java.time.Instant;
import java.util.List;
import java.util.Objects;

/**
 * The {@code x-search} service (CONTRACT.md section 5): recent posts on X about a ticker, cashtag
 * or account. Level 0 writes one {@code Finding(kind=post)} per fixture post, sourced by the post's
 * URL, after one {@code summarize} model call; the {@link ServiceDone} it returns is the take's
 * result in {@code knowledge} and the chair's counting part.
 */
@AgentSpec(name = XSearch.NAME, description = "Finds recent posts on X about a ticker, cashtag or account",
        goals = {"x-search"})
public final class XSearch {
    /** The one bid function of the grok peer on the AUCTION tasks space (CONTRACT.md section 5). */
    @BidFunction(space = Hall.TASKS)
    public double bid(Object request) {
        return Bids.bid("grok", request);
    }


    public static final String NAME = "x-search";
    private static final Logger LOG = LoggerFactory.getLogger(XSearch.class);

    @SpaceRef(Hall.KNOWLEDGE)
    Space knowledge;

    private final Street street;
    private final LiveSearch live;

    public XSearch(Street street) {
        this(street, null);
    }

    /** With a {@link LiveSearch} the service asks X itself (level 1 and up); without one it serves the fixture. */
    public XSearch(Street street, LiveSearch live) {
        this.street = Objects.requireNonNull(street, "street");
        this.live = live;
    }

    @SpaceTake(space = Hall.TASKS, lease = "5m", pollTimeout = "300ms",
            resultSpace = Hall.KNOWLEDGE, resultLease = "30d",
            description = "Recent X posts about the subject, as findings with post URLs")
    public Tagged<ServiceDone> search(XSearchRequest request) {
        String inquiryId = request.inquiryId();
        String ticker = request.ticker();
        Fixture fixture = Fixtures.of(ticker);
        if (live != null) {
            return searchLive(request, fixture);
        }
        String summary = street.ask("summarize", ticker, null,
                "Summarize what X is saying about " + request.query() + " (" + fixture.company() + ") today.");
        LOG.info("x-search {} {}: {}", inquiryId, ticker, summary);

        Instant now = Instant.now();
        List<Ref> about = List.of(Ref.ticker(ticker), Ref.company(fixture.company()));
        int count = 0;
        for (Fixture.Post post : fixture.posts()) {
            Finding finding = new Finding(inquiryId, NAME, ticker, "post", post.text(), about,
                    List.of(Source.url(post.url(), post.author() + " on X")), 0.6, now);
            knowledge.write(finding, Leases.KNOWLEDGE, Tags.of(inquiryId, ticker, NAME));
            count++;
        }
        return Tagged.of(new ServiceDone(inquiryId, ticker, NAME, count, now), Tags.of(inquiryId, ticker, NAME));
    }

    /**
     * The live path (PLAN.md section 7.3): Grok's Live Search over X, one call, the summary written
     * as one finding sourced by every post it cited. A search that fails is logged and the service
     * completes with nothing found, so the inquiry's join still fires; the chair reads the count.
     */
    private Tagged<ServiceDone> searchLive(XSearchRequest request, Fixture fixture) {
        Instant now = Instant.now();
        var tags = Tags.of(request.inquiryId(), request.ticker(), NAME);
        LiveSearch.Result result;
        try {
            result = live.search("What is X saying about " + request.query() + " (" + fixture.company()
                    + ", " + request.ticker() + ") today?");
        } catch (IOException | RuntimeException e) {
            LOG.warn("x-search {} {}: live search failed, nothing found: {}", request.inquiryId(), request.ticker(), e.toString());
            return Tagged.of(new ServiceDone(request.inquiryId(), request.ticker(), NAME, 0, now), tags);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            return Tagged.of(new ServiceDone(request.inquiryId(), request.ticker(), NAME, 0, now), tags);
        }
        LOG.info("x-search {} {} (live): {} ({} citations)", request.inquiryId(), request.ticker(), result.summary(), result.citations().size());
        List<Finding> findings = findingsFrom(request.inquiryId(), request.ticker(), fixture.company(), result, now);
        for (Finding finding : findings) {
            knowledge.write(finding, Leases.KNOWLEDGE, tags);
        }
        return Tagged.of(new ServiceDone(request.inquiryId(), request.ticker(), NAME, findings.size(), now), tags);
    }

    /** One {@code post} finding carrying the live summary, sourced by each cited post; none without citations or text. */
    static List<Finding> findingsFrom(String inquiryId, String ticker, String company, LiveSearch.Result result, Instant now) {
        if (result.summary().isBlank()) {
            return List.of();
        }
        List<Source> sources = new java.util.ArrayList<>();
        for (String url : result.citations()) {
            sources.add(Source.url(url, "a post on X"));
        }
        List<Ref> about = List.of(Ref.ticker(ticker), Ref.company(company));
        return List.of(new Finding(inquiryId, NAME, ticker, "post", result.summary(), about, List.copyOf(sources), 0.6, now));
    }
}
