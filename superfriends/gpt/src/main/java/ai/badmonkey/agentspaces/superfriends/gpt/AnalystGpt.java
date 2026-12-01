package ai.badmonkey.agentspaces.superfriends.gpt;

import ai.badmonkey.agentspaces.agent.annotation.Ballot;
import ai.badmonkey.agentspaces.agent.annotation.SpaceRef;
import ai.badmonkey.agentspaces.capabilities.vote.VoteCapability;
import ai.badmonkey.agentspaces.api.space.Matchers;
import ai.badmonkey.agentspaces.api.space.Space;
import ai.badmonkey.agentspaces.api.space.Template;
import ai.badmonkey.agentspaces.spring.SpaceAgent;
import ai.badmonkey.agentspaces.superfriends.common.Assets;
import ai.badmonkey.agentspaces.superfriends.common.Json;
import ai.badmonkey.agentspaces.superfriends.common.Leases;
import ai.badmonkey.agentspaces.superfriends.common.Questions;
import ai.badmonkey.agentspaces.superfriends.common.Recall;
import ai.badmonkey.agentspaces.superfriends.common.Tags;
import ai.badmonkey.agentspaces.superfriends.wire.Finding;
import ai.badmonkey.agentspaces.superfriends.wire.Hall;
import ai.badmonkey.agentspaces.superfriends.wire.Source;
import ai.badmonkey.agentspaces.superfriends.wire.Thesis;
import com.fasterxml.jackson.databind.JsonNode;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.time.Instant;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * The Analyst's ballot (CONTRACT.md section 8): for each {@code position:<inquiry>} proposal it
 * reads the inquiry's findings and the recall context, asks its model for a thesis, writes the
 * {@link Thesis} to {@code knowledge} so the dossier can quote it, and returns the position.
 */
@SpaceAgent(name = Hall.ANALYST_GPT, description = "Casts the Analyst's buy, sell or hold ballot from the numbers",
        goals = {"vote"})
public class AnalystGpt {

    private static final Logger log = LoggerFactory.getLogger(AnalystGpt.class);

    private final HallModel model;
    private final Assets assets;

    @SpaceRef(Hall.KNOWLEDGE)
    Space knowledge;

    public AnalystGpt(HallModel model, Assets assets) {
        this.model = model;
        this.assets = assets;
    }

    @Ballot(space = Hall.VOTES, prefix = Hall.POSITION_PREFIX, lease = "30m")
    public String vote(VoteCapability.Proposal proposal) {
        Map<String, String> q = Questions.parse(proposal.question());
        String inquiryId = q.getOrDefault("inquiry", proposal.proposalId().substring(Hall.POSITION_PREFIX.length()));
        List<Finding> findings = knowledge.readAll(
                Template.of(Finding.class).where("inquiryId", Matchers.eq(inquiryId)), 500);
        String ticker = q.getOrDefault("ticker", findings.isEmpty() ? "" : findings.get(0).ticker());
        if (ticker.isBlank()) {
            log.warn("{}: no ticker in question '{}' and no findings; holding", Hall.ANALYST_GPT, proposal.question());
            return Hall.HOLD;
        }

        StringBuilder evidence = new StringBuilder();
        for (Finding f : findings) {
            evidence.append("- [").append(f.kind()).append("] ").append(f.text()).append('\n');
        }
        String context = Recall.context(assets, ticker, proposal.question());
        String answer = model.ask("thesis", ticker, inquiryId, context,
                "Evidence for " + ticker + " (" + findings.size() + " findings):\n" + evidence
                        + "Answer as JSON {\"position\": buy|sell|hold, \"rationale\": string, \"conviction\": 0..1}.");

        JsonNode json = Json.object(answer);
        String position = Json.text(json, "position", Hall.HOLD).toLowerCase(Locale.ROOT).trim();
        if (!Hall.POSITIONS.contains(position)) {
            position = Hall.HOLD;
        }
        String rationale = Json.text(json, "rationale", answer);
        double conviction = Json.number(json, "conviction", 0.5);
        List<String> citations = findings.stream().flatMap(f -> f.sources().stream()).map(Source::url)
                .filter(u -> u != null && !u.isBlank()).distinct().toList();
        knowledge.write(new Thesis(inquiryId, ticker, Hall.ANALYST_GPT, position, rationale, conviction, citations,
                Instant.now()), Leases.KNOWLEDGE, Tags.of(inquiryId, ticker, Hall.ANALYST_GPT));
        log.info("{} votes {} on {} ({}): {}", Hall.ANALYST_GPT, position, ticker, inquiryId, rationale);
        return position;
    }
}
