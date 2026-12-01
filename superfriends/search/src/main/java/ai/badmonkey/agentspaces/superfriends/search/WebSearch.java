package ai.badmonkey.agentspaces.superfriends.search;

import ai.badmonkey.agentspaces.agent.Tagged;
import ai.badmonkey.agentspaces.agent.annotation.AgentSpec;
import ai.badmonkey.agentspaces.agent.annotation.BidFunction;
import ai.badmonkey.agentspaces.superfriends.common.Bids;
import ai.badmonkey.agentspaces.agent.annotation.SpaceTake;
import ai.badmonkey.agentspaces.api.space.Space;
import ai.badmonkey.agentspaces.superfriends.common.Leases;
import ai.badmonkey.agentspaces.superfriends.common.Tags;
import ai.badmonkey.agentspaces.superfriends.wire.Finding;
import ai.badmonkey.agentspaces.superfriends.wire.Hall;
import ai.badmonkey.agentspaces.superfriends.wire.ServiceDone;
import ai.badmonkey.agentspaces.superfriends.wire.WebSearchRequest;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.time.Instant;
import java.util.List;
import java.util.Objects;

/**
 * The {@code web-search} service (CONTRACT.md section 5): one {@code @SpaceTake} on {@code tasks} for
 * {@link WebSearchRequest}. It writes one {@code Finding(kind=web)} per result to {@code knowledge},
 * tagged {@code inquiry=, ticker=, service=}, and returns exactly one {@link ServiceDone} into
 * {@code knowledge}, the join's counting part, even when it wrote nothing.
 *
 * <p>The card the binder publishes ({@code web-search}, consumes {@code WebSearchRequest}) is the
 * service's whole registration: a running planner lists it on its next inquiry.
 */
@AgentSpec(name = WebSearch.SERVICE, description = "Searches the web for a company or ticker",
        goals = {"web evidence about a ticker"})
public final class WebSearch {
    /** The one bid function of the search peer on the AUCTION tasks space (CONTRACT.md section 5). */
    @BidFunction(space = Hall.TASKS)
    public double bid(Object request) {
        return Bids.bid("search", request);
    }


    public static final String SERVICE = "web-search";
    public static final String KIND = "web";

    private static final Logger LOG = LoggerFactory.getLogger(WebSearch.class);

    private final Space knowledge;
    private final Searcher searcher;

    public WebSearch(Space knowledge, Searcher searcher) {
        this.knowledge = Objects.requireNonNull(knowledge, "knowledge");
        this.searcher = Objects.requireNonNull(searcher, "searcher");
    }

    @SpaceTake(space = Hall.TASKS, lease = "5m", pollTimeout = "300ms",
            resultSpace = Hall.KNOWLEDGE, resultLease = "30d",
            description = "Web results about the company or ticker, as findings with their URLs")
    public Tagged<ServiceDone> search(WebSearchRequest request) {
        List<Finding> findings = searcher.search(request);
        var tags = Tags.of(request.inquiryId(), request.ticker(), SERVICE);
        for (Finding finding : findings) {
            knowledge.write(finding, Leases.KNOWLEDGE, tags);
        }
        LOG.info("web-search {} {}: {} findings", request.inquiryId(), request.ticker(), findings.size());
        return Tagged.of(new ServiceDone(request.inquiryId(), request.ticker(), SERVICE, findings.size(), Instant.now()),
                tags);
    }
}
