package ai.badmonkey.agentspaces.superfriends.grok;

import ai.badmonkey.agentspaces.agent.annotation.AgentSpec;
import ai.badmonkey.agentspaces.agent.annotation.Ballot;
import ai.badmonkey.agentspaces.agent.annotation.SpaceRef;
import ai.badmonkey.agentspaces.api.space.Space;
import ai.badmonkey.agentspaces.api.space.Template;
import ai.badmonkey.agentspaces.capabilities.vote.VoteCapability;
import ai.badmonkey.agentspaces.superfriends.common.Json;
import ai.badmonkey.agentspaces.superfriends.common.Leases;
import ai.badmonkey.agentspaces.superfriends.common.Questions;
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
import java.util.Objects;
import java.util.stream.Collectors;

import static ai.badmonkey.agentspaces.api.space.Matchers.eq;

/**
 * The Street's ballot (CONTRACT.md section 8): on a {@code position:<inquiryId>} motion, read the
 * inquiry's findings and the graph's context, ask the model for a thesis with the {@code thesis}
 * marker, write it to {@code knowledge}, and return the position. An unparseable answer is a hold.
 */
@AgentSpec(name = Hall.ANALYST_GROK, description = "The Street's analyst: Grok's buy, sell or hold with its rationale",
        goals = {"vote"})
public final class AnalystGrok {

    private static final Logger LOG = LoggerFactory.getLogger(AnalystGrok.class);
    private static final int MAX_EVIDENCE = 40;

    @SpaceRef(Hall.KNOWLEDGE)
    Space knowledge;

    private final Street street;

    public AnalystGrok(Street street) {
        this.street = Objects.requireNonNull(street, "street");
    }

    @Ballot(space = Hall.VOTES, prefix = Hall.POSITION_PREFIX, lease = "30m")
    public String vote(VoteCapability.Proposal proposal) {
        Map<String, String> question = Questions.parse(proposal.question());
        String inquiryId = question.getOrDefault("inquiry", proposal.proposalId().substring(Hall.POSITION_PREFIX.length()));
        String ticker = question.getOrDefault("ticker", "");
        List<Finding> findings = knowledge.readAll(Template.of(Finding.class).where("inquiryId", eq(inquiryId)), 500);
        String evidence = findings.stream().limit(MAX_EVIDENCE)
                .map(f -> "- [" + f.kind() + "/" + f.service() + "] " + f.text() + " (" + firstSource(f) + ")")
                .collect(Collectors.joining("\n"));
        String answer = street.ask("thesis", ticker, proposal.question(),
                "Take a position on " + ticker + " for inquiry " + inquiryId + " from the street's point of view."
                        + " Answer JSON {\"position\": \"buy\"|\"sell\"|\"hold\", \"rationale\": string,"
                        + " \"conviction\": 0..1}.\nEvidence (" + findings.size() + " findings):\n" + evidence);

        JsonNode node = Json.object(answer);
        String position = Json.text(node, "position", Hall.HOLD).trim().toLowerCase(Locale.ROOT);
        if (!Hall.POSITIONS.contains(position)) {
            LOG.info("{}: unparseable thesis for {}, holding: {}", Hall.ANALYST_GROK, inquiryId, answer);
            position = Hall.HOLD;
        }
        String rationale = Json.text(node, "rationale", "");
        double conviction = Json.number(node, "conviction", 0.5);
        List<String> citations = findings.stream().flatMap(f -> f.sources().stream()).map(Source::url)
                .filter(u -> u != null && !u.isBlank()).distinct().toList();
        Thesis thesis = new Thesis(inquiryId, ticker, Hall.ANALYST_GROK, position, rationale, conviction, citations,
                Instant.now());
        knowledge.write(thesis, Leases.KNOWLEDGE, Tags.of(inquiryId, ticker, Hall.ANALYST_GROK));
        LOG.info("{} votes {} on {} ({}): {}", Hall.ANALYST_GROK, position, ticker, inquiryId, rationale);
        return position;
    }

    private static String firstSource(Finding f) {
        if (f.sources() == null || f.sources().isEmpty()) {
            return "no source";
        }
        Source s = f.sources().get(0);
        return s.url() == null || s.url().isBlank() ? s.title() : s.url();
    }
}
