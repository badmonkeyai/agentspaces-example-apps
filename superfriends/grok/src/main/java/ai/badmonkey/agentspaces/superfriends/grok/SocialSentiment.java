package ai.badmonkey.agentspaces.superfriends.grok;

import ai.badmonkey.agentspaces.agent.Tagged;
import ai.badmonkey.agentspaces.agent.annotation.AgentSpec;
import ai.badmonkey.agentspaces.agent.annotation.CapabilityRef;
import ai.badmonkey.agentspaces.agent.annotation.SpaceRef;
import ai.badmonkey.agentspaces.agent.annotation.SpaceTake;
import ai.badmonkey.agentspaces.agent.capability.AggregateClient;
import ai.badmonkey.agentspaces.api.space.Space;
import ai.badmonkey.agentspaces.superfriends.common.Fixture;
import ai.badmonkey.agentspaces.superfriends.common.Fixtures;
import ai.badmonkey.agentspaces.superfriends.common.Json;
import ai.badmonkey.agentspaces.superfriends.common.Leases;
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
import java.util.Objects;
import java.util.stream.Collectors;

/**
 * The {@code social-sentiment} service (CONTRACT.md section 5): scores a batch of posts. One
 * {@code sentiment} model call answers {@code {score, sample}}; the score goes to {@code signals}
 * as a {@link SentimentScore}, into the push-sum epoch {@code Hall.sentimentEpoch(inquiryId)}
 * through the injected {@link AggregateClient}, and into one summarizing {@code Finding(kind=post)}.
 */
@AgentSpec(name = SocialSentiment.NAME, description = "Scores the sentiment of recent posts about a ticker",
        goals = {"social-sentiment"})
public final class SocialSentiment {

    public static final String NAME = "social-sentiment";
    private static final Logger LOG = LoggerFactory.getLogger(SocialSentiment.class);

    @SpaceRef(Hall.KNOWLEDGE)
    Space knowledge;

    @SpaceRef(Hall.SIGNALS)
    Space signals;

    /** Injected by the binder from the group's typed clients; binding fails if the group has none. */
    @CapabilityRef
    AggregateClient aggregate;

    private final Street street;

    public SocialSentiment(Street street) {
        this.street = Objects.requireNonNull(street, "street");
    }

    @SpaceTake(space = Hall.TASKS, lease = "5m", pollTimeout = "300ms",
            resultSpace = Hall.KNOWLEDGE, resultLease = "30d",
            description = "A sentiment score in [-1, 1] over recent posts, contributed to the inquiry's epoch")
    public Tagged<ServiceDone> score(SocialSentimentRequest request) {
        String inquiryId = request.inquiryId();
        String ticker = request.ticker();
        Fixture fixture = Fixtures.of(ticker);
        String posts = fixture.posts().stream().map(p -> "- " + p.author() + ": " + p.text())
                .collect(Collectors.joining("\n"));
        String answer = street.ask("sentiment", ticker, null,
                "Score the sentiment of these posts about " + ticker + " from -1 (bearish) to 1 (bullish)."
                        + " Answer JSON {\"score\": number, \"sample\": count}.\n" + posts);
        JsonNode node = Json.object(answer);
        double score = clamp(Json.number(node, "score", fixture.averagePostSentiment()));
        int sample = (int) Json.number(node, "sample", fixture.posts().size());
        Instant now = Instant.now();
        Map<String, String> tags = Tags.of(inquiryId, ticker, NAME);

        signals.write(new SentimentScore(inquiryId, ticker, NAME, score, sample, now), Leases.SIGNALS, tags);
        contribute(inquiryId, score);

        String text = String.format(Locale.ROOT, "Street sentiment on %s is %.2f over %d recent posts.", ticker, score,
                sample);
        List<Source> sources = fixture.posts().isEmpty()
                ? List.of(Source.url("https://x.example/search?q=%24" + ticker, "X search"))
                : fixture.posts().stream().map(p -> Source.url(p.url(), p.author() + " on X")).toList();
        knowledge.write(new Finding(inquiryId, NAME, ticker, "post", text,
                List.of(Ref.ticker(ticker), Ref.company(fixture.company())), sources, 0.6, now), Leases.KNOWLEDGE, tags);
        return Tagged.of(new ServiceDone(inquiryId, ticker, NAME, 1, now), tags);
    }

    private void contribute(String inquiryId, double score) {
        AggregateClient client = aggregate;
        if (client == null) {
            LOG.warn("no aggregate client; {} not contributed", Hall.sentimentEpoch(inquiryId));
            return;
        }
        try {
            client.start(Hall.sentimentEpoch(inquiryId), score);
            LOG.info("{} contributed {} to {} through the injected AggregateClient", NAME, score,
                    Hall.sentimentEpoch(inquiryId));
        } catch (RuntimeException e) {
            LOG.warn("contributing {} to {} failed: {}", score, Hall.sentimentEpoch(inquiryId), e.toString());
        }
    }

    private static double clamp(double v) {
        return Double.isNaN(v) ? 0 : Math.max(-1, Math.min(1, v));
    }
}
