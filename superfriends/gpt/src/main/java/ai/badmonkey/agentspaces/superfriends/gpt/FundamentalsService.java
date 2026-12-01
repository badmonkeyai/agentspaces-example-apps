package ai.badmonkey.agentspaces.superfriends.gpt;

import ai.badmonkey.agentspaces.agent.Tagged;
import ai.badmonkey.agentspaces.agent.annotation.SpaceRef;
import ai.badmonkey.agentspaces.agent.annotation.SpaceTake;
import ai.badmonkey.agentspaces.api.space.Space;
import ai.badmonkey.agentspaces.spring.SpaceAgent;
import ai.badmonkey.agentspaces.superfriends.common.Assets;
import ai.badmonkey.agentspaces.superfriends.common.Fixture;
import ai.badmonkey.agentspaces.superfriends.common.Fixtures;
import ai.badmonkey.agentspaces.superfriends.common.Leases;
import ai.badmonkey.agentspaces.superfriends.common.Recall;
import ai.badmonkey.agentspaces.superfriends.common.Tags;
import ai.badmonkey.agentspaces.superfriends.wire.Finding;
import ai.badmonkey.agentspaces.superfriends.wire.FundamentalsRequest;
import ai.badmonkey.agentspaces.superfriends.wire.Hall;
import ai.badmonkey.agentspaces.superfriends.wire.Ref;
import ai.badmonkey.agentspaces.superfriends.wire.ServiceDone;
import ai.badmonkey.agentspaces.superfriends.wire.Source;

import java.time.Instant;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/** The fundamentals service: one {@code Finding(kind=fundamental)} with the ratios. */
@SpaceAgent(name = "fundamentals", description = "Valuation and balance-sheet ratios for a ticker from market data",
        goals = {"fundamentals"})
public class FundamentalsService {

    static final String NAME = "fundamentals";

    private final HallModel model;
    private final Assets assets;

    @SpaceRef(Hall.KNOWLEDGE)
    Space knowledge;

    public FundamentalsService(HallModel model, Assets assets) {
        this.model = model;
        this.assets = assets;
    }

    @SpaceTake(space = Hall.TASKS, lease = "5m", pollTimeout = "300ms", resultSpace = Hall.KNOWLEDGE,
            resultLease = "30d", description = "P/E, growth, margin, leverage and cash as one finding")
    public Tagged<ServiceDone> fundamentals(FundamentalsRequest request) {
        String ticker = request.ticker();
        Fixture f = Fixtures.of(ticker);
        Fixture.Fundamentals fu = f.fundamentals();
        Map<String, String> tags = Tags.of(request.inquiryId(), ticker, NAME);

        String context = Recall.context(assets, ticker, null);
        String summary = model.ask("summarize", ticker, request.inquiryId(), context,
                "Summarize the fundamentals of " + ticker + ".");

        String text = String.format(Locale.ROOT,
                "%s fundamentals: P/E %.1f, revenue growth %.0f%%, gross margin %.0f%%, debt to equity %.1f, "
                        + "cash %.0fM on revenue %.0fM. %s",
                ticker, fu.pe(), fu.revenueGrowth() * 100, fu.grossMargin() * 100, fu.debtToEquity(),
                fu.cashMillions(), fu.revenueMillions(), summary);
        knowledge.write(new Finding(request.inquiryId(), NAME, ticker, "fundamental", text,
                List.of(Ref.ticker(ticker), Ref.company(f.company())),
                List.of(Source.url("https://marketdata.example/" + ticker.toLowerCase(Locale.ROOT) + "/fundamentals",
                        ticker + " fundamentals")), 0.85, Instant.now()), Leases.KNOWLEDGE, tags);
        return Tagged.of(new ServiceDone(request.inquiryId(), ticker, NAME, 1, Instant.now()), tags);
    }
}
