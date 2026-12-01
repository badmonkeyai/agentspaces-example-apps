package ai.badmonkey.agentspaces.superfriends.search;

import ai.badmonkey.agentspaces.superfriends.common.Fixture;
import ai.badmonkey.agentspaces.superfriends.common.Fixtures;
import ai.badmonkey.agentspaces.superfriends.wire.Finding;
import ai.badmonkey.agentspaces.superfriends.wire.Ref;
import ai.badmonkey.agentspaces.superfriends.wire.Source;
import ai.badmonkey.agentspaces.superfriends.wire.WebSearchRequest;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

/**
 * Level 0: one {@code Finding(kind=web)} per fixture web result (CONTRACT.md section 5), source = the
 * result's URL, about = the ticker and the company. No network.
 */
public final class FixtureSearcher implements Searcher {

    @Override
    public List<Finding> search(WebSearchRequest request) {
        Fixture fixture = Fixtures.of(request.ticker());
        Instant now = Instant.now();
        List<Finding> findings = new ArrayList<>();
        for (Fixture.Web web : fixture.web()) {
            findings.add(new Finding(request.inquiryId(), WebSearch.SERVICE, request.ticker(), WebSearch.KIND,
                    web.title() + ": " + web.snippet(),
                    List.of(Ref.ticker(request.ticker()), Ref.company(fixture.company())),
                    List.of(Source.url(web.url(), web.title())), 0.6, now));
        }
        return findings;
    }
}
