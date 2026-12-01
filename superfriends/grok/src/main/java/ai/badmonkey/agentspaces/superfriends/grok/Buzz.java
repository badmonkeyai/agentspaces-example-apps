package ai.badmonkey.agentspaces.superfriends.grok;

import ai.badmonkey.agentspaces.agent.Tagged;
import ai.badmonkey.agentspaces.agent.annotation.AgentSpec;
import ai.badmonkey.agentspaces.agent.annotation.SpaceRef;
import ai.badmonkey.agentspaces.agent.annotation.SpaceTake;
import ai.badmonkey.agentspaces.api.space.Space;
import ai.badmonkey.agentspaces.superfriends.common.Fixture;
import ai.badmonkey.agentspaces.superfriends.common.Fixtures;
import ai.badmonkey.agentspaces.superfriends.common.Leases;
import ai.badmonkey.agentspaces.superfriends.common.Tags;
import ai.badmonkey.agentspaces.superfriends.wire.BuzzRequest;
import ai.badmonkey.agentspaces.superfriends.wire.Finding;
import ai.badmonkey.agentspaces.superfriends.wire.Hall;
import ai.badmonkey.agentspaces.superfriends.wire.Ref;
import ai.badmonkey.agentspaces.superfriends.wire.ServiceDone;
import ai.badmonkey.agentspaces.superfriends.wire.Source;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.time.Instant;
import java.util.List;
import java.util.Locale;
import java.util.Objects;

/**
 * The {@code buzz} service (CONTRACT.md section 5): the volume and velocity of mentions. Level 0
 * writes one {@code Finding(kind=post)} with the fixture's mention counts after one model call.
 */
@AgentSpec(name = Buzz.NAME, description = "Measures the volume and velocity of mentions of a ticker on X",
        goals = {"buzz"})
public final class Buzz {

    public static final String NAME = "buzz";
    private static final Logger LOG = LoggerFactory.getLogger(Buzz.class);

    @SpaceRef(Hall.KNOWLEDGE)
    Space knowledge;

    private final Street street;

    public Buzz(Street street) {
        this.street = Objects.requireNonNull(street, "street");
    }

    @SpaceTake(space = Hall.TASKS, lease = "5m", pollTimeout = "300ms",
            resultSpace = Hall.KNOWLEDGE, resultLease = "30d",
            description = "Mention volume over the last day and its velocity against the day before")
    public Tagged<ServiceDone> measure(BuzzRequest request) {
        String inquiryId = request.inquiryId();
        String ticker = request.ticker();
        Fixture fixture = Fixtures.of(ticker);
        Fixture.Buzz buzz = fixture.buzz();
        String answer = street.ask("summarize", ticker, null,
                String.format(Locale.ROOT, "Describe the buzz around %s: %d mentions in 24h against %d the day before.",
                        ticker, buzz.mentions24h(), buzz.mentionsPrior24h()));
        LOG.info("buzz {} {}: {}", inquiryId, ticker, answer);

        Instant now = Instant.now();
        String text = String.format(Locale.ROOT,
                "%s drew %d mentions in the last 24h against %d the day before, %.1fx the prior pace.",
                ticker, buzz.mentions24h(), buzz.mentionsPrior24h(), buzz.velocity());
        Finding finding = new Finding(inquiryId, NAME, ticker, "post", text,
                List.of(Ref.ticker(ticker), Ref.company(fixture.company())),
                List.of(Source.url("https://x.example/search?q=%24" + ticker, "X mention counts")), 0.5, now);
        var tags = Tags.of(inquiryId, ticker, NAME);
        knowledge.write(finding, Leases.KNOWLEDGE, tags);
        return Tagged.of(new ServiceDone(inquiryId, ticker, NAME, 1, now), tags);
    }
}
