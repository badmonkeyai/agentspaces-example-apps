package ai.badmonkey.agentspaces.superfriends.planner;

import static ai.badmonkey.agentspaces.api.space.Matchers.eq;

import ai.badmonkey.agentspaces.agent.Tagged;
import ai.badmonkey.agentspaces.agent.annotation.OnEstimate;
import ai.badmonkey.agentspaces.agent.annotation.SpaceRef;
import ai.badmonkey.agentspaces.api.space.Space;
import ai.badmonkey.agentspaces.api.space.Template;
import ai.badmonkey.agentspaces.capabilities.aggregate.PushSumAggregate;
import ai.badmonkey.agentspaces.spring.SpaceAgent;
import ai.badmonkey.agentspaces.superfriends.common.Tags;
import ai.badmonkey.agentspaces.superfriends.wire.Hall;
import ai.badmonkey.agentspaces.superfriends.wire.Inquiry;
import ai.badmonkey.agentspaces.superfriends.wire.SentimentEstimate;

import java.time.Instant;

/**
 * Sensing (CONTRACT.md section 7 item 4): when the push-sum epoch {@code sentiment:<inquiryId>} has
 * settled for eight ticks, write the fleet-wide average once; the join takes it as its optional part.
 */
@SpaceAgent(name = "sentiment-watch", description = "Records the settled fleet-wide sentiment of an inquiry",
        goals = {"sense sentiment"})
public class SentimentWatch {

    @SpaceRef(Hall.INQUIRIES)
    Space inquiries;

    @OnEstimate(prefix = Hall.SENTIMENT_PREFIX, settle = "PT8S", tolerance = 0.01,
            resultSpace = Hall.KNOWLEDGE, resultLease = "30d",
            description = "Writes the settled sentiment estimate of an inquiry")
    public Tagged<SentimentEstimate> settled(PushSumAggregate.Estimate estimate) {
        String id = estimate.epochId().substring(Hall.SENTIMENT_PREFIX.length());
        String ticker = inquiries.read(Template.of(Inquiry.class).where("inquiryId", eq(id)))
                .map(Inquiry::ticker).orElse("");
        return Tagged.of(new SentimentEstimate(id, ticker, estimate.value(), estimate.ticks(), Instant.now()),
                Tags.of(id, ticker, Chair.SERVICE));
    }
}
