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
import ai.badmonkey.agentspaces.superfriends.wire.Hall;
import ai.badmonkey.agentspaces.superfriends.wire.OptionsChainRequest;
import ai.badmonkey.agentspaces.superfriends.wire.Ref;
import ai.badmonkey.agentspaces.superfriends.wire.ServiceDone;
import ai.badmonkey.agentspaces.superfriends.wire.Source;

import java.time.Instant;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/** The options-chain service: one {@code Finding(kind=option)} with IV, put/call and unusual activity. */
@SpaceAgent(name = "options-chain", description = "Implied volatility, put/call ratio and unusual options activity for a ticker",
        goals = {"options-chain"})
public class OptionsChainService {

    static final String NAME = "options-chain";

    private final HallModel model;
    private final Assets assets;

    @SpaceRef(Hall.KNOWLEDGE)
    Space knowledge;

    public OptionsChainService(HallModel model, Assets assets) {
        this.model = model;
        this.assets = assets;
    }

    @SpaceTake(space = Hall.TASKS, lease = "5m", pollTimeout = "300ms", resultSpace = Hall.KNOWLEDGE,
            resultLease = "30d", description = "The options chain read as one finding")
    public Tagged<ServiceDone> optionsChain(OptionsChainRequest request) {
        String ticker = request.ticker();
        Fixture f = Fixtures.of(ticker);
        Fixture.Options o = f.options();
        Map<String, String> tags = Tags.of(request.inquiryId(), ticker, NAME);

        String context = Recall.context(assets, ticker, null);
        String summary = model.ask("summarize", ticker, request.inquiryId(), context,
                "Summarize the options positioning in " + ticker + " into earnings on " + f.nextEarnings() + ".");

        String text = String.format(Locale.ROOT,
                "%s options: implied volatility %.0f%%, put/call ratio %.2f, unusual activity: %s (near strike %.0f);"
                        + " next earnings %s. %s",
                ticker, o.impliedVolatility() * 100, o.putCallRatio(), o.unusual(), o.nearStrike(), f.nextEarnings(),
                summary);
        knowledge.write(new Finding(request.inquiryId(), NAME, ticker, "option", text,
                List.of(Ref.ticker(ticker), Ref.company(f.company())),
                List.of(Source.url("https://options.example/" + ticker.toLowerCase(Locale.ROOT) + "/chain",
                        ticker + " options chain")), 0.8, Instant.now()), Leases.KNOWLEDGE, tags);
        return Tagged.of(new ServiceDone(request.inquiryId(), ticker, NAME, 1, Instant.now()), tags);
    }
}
