package ai.badmonkey.agentspaces.superfriends.claude;

import ai.badmonkey.agentspaces.agent.annotation.Ballot;
import ai.badmonkey.agentspaces.api.space.Space;
import ai.badmonkey.agentspaces.api.space.Template;
import ai.badmonkey.agentspaces.capabilities.vote.VoteCapability;
import ai.badmonkey.agentspaces.micronaut.SpaceAgent;
import ai.badmonkey.agentspaces.superfriends.common.Json;
import ai.badmonkey.agentspaces.superfriends.common.Questions;
import ai.badmonkey.agentspaces.superfriends.wire.Finding;
import ai.badmonkey.agentspaces.superfriends.wire.Hall;
import ai.badmonkey.agentspaces.superfriends.wire.Inquiry;
import ai.badmonkey.agentspaces.superfriends.wire.Source;
import ai.badmonkey.agentspaces.superfriends.wire.Thesis;
import com.fasterxml.jackson.databind.JsonNode;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.time.Instant;
import java.util.List;
import java.util.Locale;
import java.util.Map;

import static ai.badmonkey.agentspaces.api.space.Matchers.eq;

/**
 * The ballot agent {@code analyst-claude} (CONTRACT.md section 8). It parses ticker and inquiry
 * from the chair's question ({@code ticker=T;inquiry=ID;findings=n;sentiment=v}), gathers the
 * inquiry's findings and the recall context, asks its model for a thesis (marker {@code thesis}),
 * writes the {@link Thesis} to knowledge so the dossier can quote it, and returns the position.
 * An unparseable answer is a {@code hold}.
 */
@SpaceAgent(name = Hall.ANALYST_CLAUDE, description = "Claude's analyst: reads the risk factors and casts the claude ballot on a position", goals = {"vote"})
public class Analyst {

    private static final Logger LOG = LoggerFactory.getLogger(Analyst.class);

    private final Librarian librarian;

    public Analyst(Librarian librarian) {
        this.librarian = librarian;
    }

    @Ballot(space = Hall.VOTES, prefix = Hall.POSITION_PREFIX, lease = "30m")
    public String vote(VoteCapability.Proposal proposal) {
        Map<String, String> question = Questions.parse(proposal.question());
        String inquiryId = question.getOrDefault("inquiry", proposal.proposalId().substring(Hall.POSITION_PREFIX.length()));
        String ticker = question.get("ticker");
        Space knowledge = librarian.space(Hall.KNOWLEDGE);
        if (ticker == null || ticker.isBlank()) {
            ticker = librarian.space(Hall.INQUIRIES)
                    .readAll(Template.of(Inquiry.class).where("inquiryId", eq(inquiryId)), 1).stream()
                    .map(Inquiry::ticker).findFirst().orElse("");
        }
        List<Finding> findings = knowledge.readAll(Template.of(Finding.class).where("inquiryId", eq(inquiryId)), 500);
        StringBuilder evidence = new StringBuilder();
        for (Finding f : findings) {
            evidence.append("- [").append(f.kind()).append("] ").append(f.text()).append('\n');
        }
        List<String> citations = findings.stream().flatMap(f -> f.sources().stream()).map(Source::url)
                .filter(u -> u != null && !u.isBlank()).distinct().toList();
        String answer = librarian.ask("thesis", ticker, proposal.question(),
                "As the analyst who reads the risk factors, give a position on " + ticker + " (buy, sell or hold) for"
                        + " inquiry " + inquiryId + " as JSON {\"position\",\"rationale\",\"conviction\"} from this evidence:\n"
                        + evidence);
        JsonNode node = Json.object(answer);
        String position = Json.text(node, "position", Hall.HOLD).toLowerCase(Locale.ROOT).strip();
        if (!Hall.POSITIONS.contains(position)) {
            LOG.warn("analyst-claude could not parse a position from '{}'; holding", answer);
            position = Hall.HOLD;
        }
        String rationale = Json.text(node, "rationale", "No rationale parsed from the model's answer.");
        double conviction = Json.number(node, "conviction", 0.5);
        librarian.writeKnowledge(new Thesis(inquiryId, ticker, Hall.ANALYST_CLAUDE, position, rationale, conviction,
                citations, Instant.now()), inquiryId, ticker, Hall.ANALYST_CLAUDE);
        LOG.info("analyst-claude votes {} on {} ({}): {}", position, ticker, inquiryId, rationale);
        return position;
    }
}
