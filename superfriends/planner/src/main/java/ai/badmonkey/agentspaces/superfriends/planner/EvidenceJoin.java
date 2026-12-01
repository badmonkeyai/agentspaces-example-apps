package ai.badmonkey.agentspaces.superfriends.planner;

import ai.badmonkey.agentspaces.agent.Tagged;
import ai.badmonkey.agentspaces.agent.annotation.Part;
import ai.badmonkey.agentspaces.agent.annotation.SpaceJoin;
import ai.badmonkey.agentspaces.agent.join.Joined;
import ai.badmonkey.agentspaces.spring.SpaceAgent;
import ai.badmonkey.agentspaces.superfriends.common.Tags;
import ai.badmonkey.agentspaces.superfriends.wire.EvidenceExpected;
import ai.badmonkey.agentspaces.superfriends.wire.EvidenceJoined;
import ai.badmonkey.agentspaces.superfriends.wire.Hall;
import ai.badmonkey.agentspaces.superfriends.wire.SentimentEstimate;
import ai.badmonkey.agentspaces.superfriends.wire.ServiceDone;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

/**
 * The gather's fan-in (CONTRACT.md section 7 item 2): once the expectation and as many
 * {@link ServiceDone}s as it counts are in {@code knowledge}, and the optional sentiment estimate has
 * had its settle period to land, one {@link EvidenceJoined} goes to {@code inquiries}. LEASED mode:
 * once per inquiry across every planner replica.
 */
@SpaceAgent(name = "evidence-join", description = "Joins the services' completions into one evidence record",
        goals = {"join evidence"})
public class EvidenceJoin {

    @SpaceJoin(space = Hall.KNOWLEDGE, key = "inquiryId", mode = SpaceJoin.Mode.LEASED, settle = "5s",
            resultSpace = Hall.INQUIRIES, resultLease = "1h",
            parts = {@Part(EvidenceExpected.class),
                     @Part(value = ServiceDone.class, countedBy = "EvidenceExpected.services"),
                     @Part(value = SentimentEstimate.class, optional = true)})
    public Tagged<EvidenceJoined> joined(Joined j) {
        EvidenceExpected expected = j.get(EvidenceExpected.class);
        List<ServiceDone> done = j.all(ServiceDone.class);
        Optional<SentimentEstimate> sentiment = j.find(SentimentEstimate.class);
        int findings = done.stream().mapToInt(ServiceDone::findings).sum();
        List<String> services = done.stream().map(ServiceDone::service).distinct().sorted().toList();
        EvidenceJoined evidence = new EvidenceJoined(j.key(), expected.ticker(), findings, services,
                sentiment.map(SentimentEstimate::value).orElse(0.0), sentiment.isPresent(), Instant.now());
        return Tagged.of(evidence, Tags.of(j.key(), expected.ticker(), Chair.SERVICE));
    }
}
