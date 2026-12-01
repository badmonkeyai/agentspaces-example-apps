package ai.badmonkey.agentspaces.superfriends.claude;

import ai.badmonkey.agentspaces.agent.Tagged;
import ai.badmonkey.agentspaces.agent.annotation.SpaceTake;
import ai.badmonkey.agentspaces.api.space.Template;
import ai.badmonkey.agentspaces.micronaut.SpaceAgent;
import ai.badmonkey.agentspaces.superfriends.common.Fixture;
import ai.badmonkey.agentspaces.superfriends.common.Fixtures;
import ai.badmonkey.agentspaces.superfriends.common.Tags;
import ai.badmonkey.agentspaces.superfriends.wire.DeckRequest;
import ai.badmonkey.agentspaces.superfriends.wire.Dossier;
import ai.badmonkey.agentspaces.superfriends.wire.Finding;
import ai.badmonkey.agentspaces.superfriends.wire.Hall;
import ai.badmonkey.agentspaces.superfriends.wire.Thesis;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

import static ai.badmonkey.agentspaces.api.space.Matchers.eq;

/**
 * The {@code deck} service: the slides as Marp Markdown (one slide per {@code ---}), built by the
 * model (marker {@code deck}) from the dossier when there is one, else from the findings and theses.
 * Live, a PowerPoint or Marp MCP server would render it; the Markdown is the fleet's record either way.
 * The Markdown is also published to the content swarm as {@code deck.md} for the inquiry's file pack.
 */
@SpaceAgent(name = Deck.SERVICE, description = "Builds the slide deck for an inquiry as Marp Markdown", goals = {"deck"})
public class Deck {

    public static final String SERVICE = "deck";
    private static final Logger LOG = LoggerFactory.getLogger(Deck.class);
    private static final String FRONT_MATTER = "---\nmarp: true\n---\n\n";

    private final Librarian librarian;

    public Deck(Librarian librarian) {
        this.librarian = librarian;
    }

    @SpaceTake(space = Hall.TASKS, lease = "5m", pollTimeout = "300ms",
               resultSpace = Hall.REPORTS, resultLease = "30d",
               description = "A Marp Markdown deck summarizing the inquiry")
    public Tagged<ai.badmonkey.agentspaces.superfriends.wire.Deck> build(DeckRequest request) {
        String inquiryId = request.inquiryId();
        String ticker = request.ticker();
        Fixture fixture = Fixtures.of(ticker);
        Optional<Dossier> dossier = librarian.space(Hall.REPORTS)
                .readAll(Template.of(Dossier.class).where("inquiryId", eq(inquiryId)), 1).stream().findFirst();
        StringBuilder brief = new StringBuilder();
        if (dossier.isPresent()) {
            brief.append(dossier.get().markdown());
        } else {
            List<Finding> findings = librarian.space(Hall.KNOWLEDGE)
                    .readAll(Template.of(Finding.class).where("inquiryId", eq(inquiryId)), 100);
            List<Thesis> theses = librarian.space(Hall.KNOWLEDGE)
                    .readAll(Template.of(Thesis.class).where("inquiryId", eq(inquiryId)), 20);
            for (Finding f : findings) {
                brief.append("- ").append(f.kind()).append(": ").append(f.text()).append('\n');
            }
            for (Thesis t : theses) {
                brief.append("- ").append(t.author()).append(" says ").append(t.position()).append(": ")
                        .append(t.rationale()).append('\n');
            }
        }
        String answer = librarian.ask("deck", ticker, null,
                "Build a six-slide Marp deck for " + fixture.company() + " (" + ticker + "), inquiry " + inquiryId
                        + ", from this brief. Separate slides with ---.\n" + brief);
        String markdown = answer.strip();
        if (!markdown.startsWith("---")) {
            markdown = FRONT_MATTER + "# " + fixture.company() + " (" + ticker + ")\n\n---\n\n" + markdown + "\n";
        }
        LOG.info("deck {} {}: {} chars", inquiryId, ticker, markdown.length());
        librarian.publish(inquiryId, ticker, Hall.ARTIFACT_DECK, "deck.md", "text/markdown", markdown);
        return Tagged.of(new ai.badmonkey.agentspaces.superfriends.wire.Deck(inquiryId, ticker, markdown, Instant.now()),
                Tags.of(inquiryId, ticker, SERVICE));
    }
}
