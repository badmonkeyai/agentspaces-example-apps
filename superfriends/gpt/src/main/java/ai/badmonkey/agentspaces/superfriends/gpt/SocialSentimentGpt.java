package ai.badmonkey.agentspaces.superfriends.gpt;

import ai.badmonkey.agentspaces.agent.Tagged;
import ai.badmonkey.agentspaces.agent.annotation.CapabilityRef;
import ai.badmonkey.agentspaces.agent.annotation.SpaceRef;
import ai.badmonkey.agentspaces.agent.annotation.SpaceTake;
import ai.badmonkey.agentspaces.agent.capability.AggregateClient;
import ai.badmonkey.agentspaces.api.space.Space;
import ai.badmonkey.agentspaces.spring.SpaceAgent;
import ai.badmonkey.agentspaces.superfriends.common.Fixture;
import ai.badmonkey.agentspaces.superfriends.common.Fixtures;
import ai.badmonkey.agentspaces.superfriends.common.Json;
import ai.badmonkey.agentspaces.superfriends.common.Leases;
import ai.badmonkey.agentspaces.superfriends.common.Recall;
import ai.badmonkey.agentspaces.superfriends.common.Tags;
import ai.badmonkey.agentspaces.superfriends.wire.Finding;
import ai.badmonkey.agentspaces.superfriends.wire.Hall;
import ai.badmonkey.agentspaces.superfriends.wire.Ref;
import ai.badmonkey.agentspaces.superfriends.wire.SentimentScore;
import ai.badmonkey.agentspaces.superfriends.wire.ServiceDone;
import ai.badmonkey.agentspaces.superfriends.wire.SocialSentimentRequest;
import ai.badmonkey.agentspaces.superfriends.wire.Source;
import com.fasterxml.jackson.databind.JsonNode;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.time.Instant;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * The gpt peer also offers {@code social-sentiment}, the street's home service on grok, so the AUCTION
 * tasks space has two bidders for it. The gpt bid carries the visitor fit factor (see {@code Bids}),
 * so grok takes the task while it is up and gpt takes it when grok is gone: cost-aware allocation
 * with no router.
 */
@SpaceAgent(name = SocialSentimentGpt.NAME, description = "Scores the sentiment of recent posts about a ticker (gpt's offer)",
        goals = {"social-sentiment"})
public class SocialSentimentGpt {

    public static final String NAME = "social-sentiment-gpt";
    static final String SERVICE = "social-sentiment";
    private static final Logger LOG = LoggerFactory.getLogger(SocialSentimentGpt.class);

    @SpaceRef(Hall.KNOWLEDGE)
    Space knowledge;
    @SpaceRef(Hall.SIGNALS)
    Space signals;
    /** The group's push-sum client, injected by the binder. */
    @CapabilityRef
    AggregateClient aggregate;

    private final HallModel model;
    private final ai.badmonkey.agentspaces.superfriends.common.Assets assets;

    public SocialSentimentGpt(HallModel model, ai.badmonkey.agentspaces.superfriends.common.Assets assets) {
        this.model = model;
        this.assets = assets;
    }

    @SpaceTake(space = Hall.TASKS, lease = "5m", pollTimeout = "300ms", resultSpace = Hall.KNOWLEDGE,
            resultLease = "30d", description = "A sentiment score in [-1, 1] over recent posts, contributed to the inquiry's epoch")
    public Tagged<ServiceDone> score(SocialSentimentRequest request) {
        String inquiryId = request.inquiryId();
        String ticker = request.ticker();
        Fixture fixture = Fixtures.of(ticker);
        Map<String, String> tags = Tags.of(inquiryId, ticker, SERVICE);
        String posts = fixture.posts().stream().map(p -> "- " + p.author() + ": " + p.text())
                .collect(Collectors.joining("\n"));
        String context = Recall.context(assets, ticker, null);
        String answer = model.ask("sentiment", ticker, inquiryId, context,
                "Score the sentiment of these posts about " + ticker + " from -1 (bearish) to 1 (bullish)."
                        + " Answer JSON {\"score\": number, \"sample\": count}.\n" + posts);
        JsonNode node = Json.object(answer);
        double score = Math.max(-1, Math.min(1, Json.number(node, "score", fixture.averagePostSentiment())));
        int sample = (int) Json.number(node, "sample", fixture.posts().size());
        Instant now = Instant.now();
        signals.write(new SentimentScore(inquiryId, ticker, SERVICE, score, sample, now), Leases.SIGNALS, tags);
        try {
            aggregate.start(Hall.sentimentEpoch(inquiryId), score);
        } catch (RuntimeException e) {
            LOG.warn("contributing {} to {} failed: {}", score, Hall.sentimentEpoch(inquiryId), e.toString());
        }
        String text = String.format(Locale.ROOT, "Street sentiment on %s is %.2f over %d recent posts (scored by gpt).",
                ticker, score, sample);
        List<Source> sources = fixture.posts().stream().map(p -> Source.url(p.url(), p.author() + " on X")).toList();
        knowledge.write(new Finding(inquiryId, SERVICE, ticker, "post", text,
                List.of(Ref.ticker(ticker), Ref.company(fixture.company())),
                sources.isEmpty() ? List.of(Source.url("https://x.example/search?q=%24" + ticker, "X search")) : sources,
                0.6, now), Leases.KNOWLEDGE, tags);
        return Tagged.of(new ServiceDone(inquiryId, ticker, SERVICE, 1, now), tags);
    }
}
