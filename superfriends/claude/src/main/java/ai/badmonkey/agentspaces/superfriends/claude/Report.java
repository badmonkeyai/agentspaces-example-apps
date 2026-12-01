package ai.badmonkey.agentspaces.superfriends.claude;

import ai.badmonkey.agentspaces.agent.Tagged;
import ai.badmonkey.agentspaces.agent.annotation.SpaceTake;
import ai.badmonkey.agentspaces.agent.capability.VoteClient;
import ai.badmonkey.agentspaces.agent.reduce.Reductions;
import ai.badmonkey.agentspaces.api.space.Space;
import ai.badmonkey.agentspaces.api.space.Template;
import ai.badmonkey.agentspaces.capabilities.vote.VoteCapability;
import ai.badmonkey.agentspaces.micronaut.SpaceAgent;
import ai.badmonkey.agentspaces.superfriends.common.Fixture;
import ai.badmonkey.agentspaces.superfriends.common.Fixtures;
import ai.badmonkey.agentspaces.superfriends.common.Tags;
import ai.badmonkey.agentspaces.superfriends.wire.Dossier;
import ai.badmonkey.agentspaces.superfriends.wire.Finding;
import ai.badmonkey.agentspaces.superfriends.wire.Hall;
import ai.badmonkey.agentspaces.superfriends.wire.PositionBook;
import ai.badmonkey.agentspaces.superfriends.wire.ReportRequest;
import ai.badmonkey.agentspaces.superfriends.wire.SentimentEstimate;
import ai.badmonkey.agentspaces.superfriends.wire.Source;
import ai.badmonkey.agentspaces.superfriends.wire.Thesis;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.time.Instant;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;

import static ai.badmonkey.agentspaces.api.space.Matchers.eq;

/**
 * The {@code report} service (CONTRACT.md section 8): the dossier. The Summary comes from the model
 * (marker {@code report}); Evidence, Theses, Decision, Position, Sentiment and Sources are generated
 * from the spaces, not the model: the audit trail rendered. {@code findingIds} are the knowledge
 * entry ids read with {@code readAllEntries}. The Markdown is also published to the content swarm
 * as {@code dossier.md}, announced with an {@code Artifact}, for the inquiry's file pack.
 */
@SpaceAgent(name = Report.SERVICE, description = "Writes the research dossier for an inquiry from the hall's knowledge", goals = {"report"})
public class Report {

    public static final String SERVICE = "report";
    private static final Logger LOG = LoggerFactory.getLogger(Report.class);

    private final Librarian librarian;

    public Report(Librarian librarian) {
        this.librarian = librarian;
    }

    @SpaceTake(space = Hall.TASKS, lease = "5m", pollTimeout = "300ms",
               resultSpace = Hall.REPORTS, resultLease = "30d",
               description = "The Markdown dossier: summary, evidence, theses, decision, position, sentiment, sources")
    public Tagged<Dossier> write(ReportRequest request) {
        String inquiryId = request.inquiryId();
        String ticker = request.ticker();
        Fixture fixture = Fixtures.of(ticker);
        Space knowledge = librarian.space(Hall.KNOWLEDGE);

        List<Space.Entry<Finding>> findings = knowledge.readAllEntries(
                Template.of(Finding.class).where("inquiryId", eq(inquiryId)), 500);
        List<Thesis> theses = knowledge.readAll(Template.of(Thesis.class).where("inquiryId", eq(inquiryId)), 50);
        Optional<SentimentEstimate> sentiment = knowledge.readAll(
                Template.of(SentimentEstimate.class).where("inquiryId", eq(inquiryId)), 1).stream().findFirst();
        Optional<PositionBook> position = Reductions.current(librarian.space(Hall.ORDERS), PositionBook.class,
                "position", ticker).map(Space.Entry::value);
        Optional<VoteCapability.Decision> decision = decision(Hall.positionProposal(inquiryId));

        // The model writes the summary; everything after it is the space's own account.
        StringBuilder evidence = new StringBuilder();
        for (Space.Entry<Finding> e : findings) {
            evidence.append("- [").append(e.value().kind()).append("] ").append(e.value().text()).append('\n');
        }
        String answer = librarian.ask("report", ticker, "What should we conclude about " + ticker + "?",
                "Write the Summary section of a research dossier on " + fixture.company() + " (" + ticker
                        + ") for inquiry " + inquiryId + ", in one paragraph, from this evidence:\n" + evidence);
        String summary = summaryOf(answer);

        StringBuilder md = new StringBuilder();
        md.append("# ").append(fixture.company()).append(" (").append(ticker).append("): research dossier\n\n");
        md.append("Inquiry `").append(inquiryId).append("`, written by ").append(Librarian.PEER).append(" on ")
                .append(Instant.now()).append(".\n\n");
        md.append("## Summary\n\n").append(summary.isBlank() ? "(no summary)" : summary).append("\n\n");

        md.append("## Evidence\n\n");
        if (findings.isEmpty()) {
            md.append("No findings on record for this inquiry.\n");
        }
        Map<String, String> sources = new LinkedHashMap<>();
        List<String> findingIds = new ArrayList<>();
        for (Space.Entry<Finding> e : findings) {
            Finding f = e.value();
            findingIds.add(e.entryId().value());
            String cite = f.sources().isEmpty() ? "" : " (" + cite(f.sources().get(0)) + ")";
            md.append("- **").append(f.kind()).append("** via `").append(f.service()).append("`: ").append(f.text())
                    .append(cite).append(" `").append(e.entryId().value()).append("`\n");
            for (Source s : f.sources()) {
                String key = s.url().isBlank() ? "entry:" + s.entryId() : s.url();
                sources.putIfAbsent(key, s.title());
            }
        }

        md.append("\n## Theses\n\n");
        if (theses.isEmpty()) {
            md.append("No analyst has written a thesis yet.\n");
        }
        for (Thesis t : theses) {
            md.append("- **").append(t.author()).append("**: ").append(t.position()).append(String.format(Locale.ROOT,
                    " (conviction %.2f)", t.conviction())).append(" - ").append(t.rationale()).append('\n');
        }

        md.append("\n## Decision\n\n");
        if (decision.isPresent()) {
            VoteCapability.Decision d = decision.get();
            md.append("Proposal `").append(d.proposalId()).append("` decided **").append(d.winner()).append("**; tally: ");
            md.append(tally(d.tally())).append(".\n");
        } else {
            md.append("No decision recorded for `").append(Hall.positionProposal(inquiryId)).append("` yet.\n");
        }

        md.append("\n## Position\n\n");
        if (position.isPresent()) {
            PositionBook p = position.get();
            md.append(String.format(Locale.ROOT, "%s: %d shares over %d fills, notional %.2f; last filled by %s for %s.\n",
                    p.ticker(), p.quantity(), p.fills(), p.notional(), p.lastFillBy(), p.lastInquiryId()));
        } else {
            md.append("No paper position in ").append(ticker).append(".\n");
        }

        md.append("\n## Sentiment\n\n");
        if (sentiment.isPresent()) {
            SentimentEstimate s = sentiment.get();
            md.append(String.format(Locale.ROOT, "Fleet-wide estimate %.2f after %d ticks (as of %s).\n",
                    s.value(), s.ticks(), s.asOf()));
        } else {
            md.append("No settled sentiment estimate for this inquiry.\n");
        }

        md.append("\n## Sources\n\n");
        if (sources.isEmpty()) {
            md.append("None cited.\n");
        }
        sources.forEach((url, title) -> md.append("- ").append(url)
                .append(title == null || title.isBlank() ? "" : " - " + title).append('\n'));

        Dossier dossier = new Dossier(inquiryId, ticker, md.toString(), List.copyOf(findingIds), Librarian.PEER, Instant.now());
        LOG.info("report {} {}: {} findings, {} theses, decision {}", inquiryId, ticker, findings.size(), theses.size(),
                decision.map(VoteCapability.Decision::winner).orElse("none"));
        librarian.publish(inquiryId, ticker, Hall.ARTIFACT_DOSSIER, "dossier.md", "text/markdown", dossier.markdown());
        return Tagged.of(dossier, tags(inquiryId, ticker));
    }

    /** The vote capability's decision for the inquiry's proposal, or empty when the vote is open or absent. */
    Optional<VoteCapability.Decision> decision(String proposalId) {
        try {
            return librarian.fleet().group().capability(VoteClient.class).decision(proposalId);
        } catch (RuntimeException e) {
            LOG.debug("no decision readable for {}: {}", proposalId, e.toString());
            return Optional.empty();
        }
    }

    /** The model's Summary section if it wrote one, else its whole answer. */
    static String summaryOf(String answer) {
        if (answer == null) {
            return "";
        }
        int at = answer.indexOf("## Summary");
        if (at < 0) {
            return answer.strip();
        }
        int from = answer.indexOf('\n', at);
        if (from < 0) {
            return "";
        }
        int next = answer.indexOf("\n## ", from);
        return (next < 0 ? answer.substring(from) : answer.substring(from, next)).strip();
    }

    static String cite(Source s) {
        if (!s.url().isBlank()) {
            return s.title().isBlank() ? s.url() : s.title() + ", " + s.url();
        }
        return s.title().isBlank() ? "entry " + s.entryId() : s.title() + ", entry " + s.entryId();
    }

    static String tally(Map<String, Integer> tally) {
        StringBuilder out = new StringBuilder();
        tally.forEach((option, votes) -> {
            if (!out.isEmpty()) {
                out.append(", ");
            }
            out.append(option).append('=').append(votes);
        });
        return out.isEmpty() ? "none" : out.toString();
    }

    /** Tags for a report-phase write, when one is made outside the take's result. */
    static Map<String, String> tags(String inquiryId, String ticker) {
        return Tags.of(inquiryId, ticker, SERVICE);
    }
}
