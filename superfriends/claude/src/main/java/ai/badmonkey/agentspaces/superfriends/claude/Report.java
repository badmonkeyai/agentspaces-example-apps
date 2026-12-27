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
import ai.badmonkey.agentspaces.superfriends.wire.Inquiry;
import ai.badmonkey.agentspaces.superfriends.wire.PositionBook;
import ai.badmonkey.agentspaces.superfriends.wire.ReportRequest;
import ai.badmonkey.agentspaces.superfriends.wire.SentimentEstimate;
import ai.badmonkey.agentspaces.superfriends.wire.Source;
import ai.badmonkey.agentspaces.superfriends.wire.Thesis;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.time.Instant;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

import static ai.badmonkey.agentspaces.api.space.Matchers.eq;

/**
 * The {@code report} service (CONTRACT.md section 8): the dossier. The Decision leads, then the
 * Summary, which comes from the model (marker {@code report}); Decision, Theses, Evidence, Position,
 * Sentiment and Sources are generated from the spaces, not the model: the audit trail rendered. {@code findingIds} are the knowledge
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
               description = "The Markdown dossier: decision, summary, theses, evidence, position, sentiment, sources")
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

        List<Evidence> evidenceEntries = findings.stream().map(e -> new Evidence(e.entryId().value(), e.value())).toList();
        List<String> findingIds = evidenceEntries.stream().map(Evidence::entryId).toList();
        String question = librarian.space(Hall.INQUIRIES).read(Template.of(Inquiry.class).where("inquiryId", eq(inquiryId)))
                .map(Inquiry::question).orElse("");
        String markdown = markdown(new Facts(fixture.company(), ticker, inquiryId, question, summary, evidenceEntries,
                theses, decision, position, sentiment, Fixtures.find(ticker).isPresent(), Instant.now()));

        Dossier dossier = new Dossier(inquiryId, ticker, markdown, List.copyOf(findingIds), Librarian.PEER, Instant.now());
        LOG.info("report {} {}: {} findings, {} theses, decision {}", inquiryId, ticker, findings.size(), theses.size(),
                decision.map(VoteCapability.Decision::winner).orElse("none"));
        librarian.publish(inquiryId, ticker, Hall.ARTIFACT_DOSSIER, "dossier.md", "text/markdown", dossier.markdown());
        return Tagged.of(dossier, tags(inquiryId, ticker));
    }

    /** One finding as the dossier cites it: the knowledge entry id and the record. */
    record Evidence(String entryId, Finding finding) {
    }

    /** What the dossier is written from: the model's summary and the spaces' own records. */
    record Facts(String company, String ticker, String inquiryId, String question, String summary,
                 List<Evidence> findings, List<Thesis> theses, Optional<VoteCapability.Decision> decision,
                 Optional<PositionBook> position, Optional<SentimentEstimate> sentiment, boolean fixtureData,
                 Instant writtenAt) {
    }

    /**
     * The dossier's Markdown. The decision comes first; the evidence lists each text once, with every
     * service and entry that reported it, and leaves the summary to its own section.
     */
    static String markdown(Facts facts) {
        StringBuilder md = new StringBuilder();
        md.append("# ").append(facts.company()).append(" (").append(facts.ticker()).append("): research dossier\n\n");
        if (!facts.question().isBlank()) {
            md.append("Question: ").append(facts.question().strip()).append("\n\n");
        }
        md.append("Inquiry `").append(facts.inquiryId()).append("`, written by ").append(Librarian.PEER).append(" on ")
                .append(facts.writtenAt()).append(".\n\n");

        md.append("## Decision\n\n");
        if (facts.decision().isPresent()) {
            VoteCapability.Decision d = facts.decision().get();
            int forWinner = d.tally().getOrDefault(d.winner(), 0);
            int against = d.tally().values().stream().mapToInt(Integer::intValue).sum() - forWinner;
            md.append("**").append(capitalize(d.winner())).append("**, ").append(forWinner).append(" to ").append(against)
                    .append(" (tally: ").append(tally(d.tally())).append("; proposal `").append(d.proposalId()).append("`).\n\n");
            for (Thesis t : facts.theses()) {
                if (!d.winner().equalsIgnoreCase(t.position())) {
                    md.append("- Dissent from ").append(t.author()).append(": ").append(t.position()).append(".\n");
                }
            }
        } else {
            md.append("No decision recorded for `").append(Hall.positionProposal(facts.inquiryId())).append("` yet.\n\n");
        }
        facts.position().filter(p -> facts.inquiryId().equals(p.lastInquiryId())).ifPresent(p -> md.append(String.format(
                Locale.ROOT, "- Paper fill: %d %s in the book after %d fill%s, notional %.2f; %s made the last fill, for this inquiry.\n",
                p.quantity(), p.ticker(), p.fills(), p.fills() == 1 ? "" : "s", p.notional(), p.lastFillBy())));
        if (facts.fixtureData()) {
            md.append("- Data: the company, filings and market data are fictional fixture data (`fixtures/")
                    .append(facts.ticker().toUpperCase(Locale.ROOT)).append(".json`).\n");
        }

        md.append("\n## Summary\n\n").append(facts.summary().isBlank() ? "(no summary)" : facts.summary()).append("\n");

        md.append("\n## Theses\n\n");
        if (facts.theses().isEmpty()) {
            md.append("No analyst has written a thesis yet.\n");
        }
        for (Thesis t : facts.theses()) {
            md.append("- **").append(t.author()).append("**: ").append(t.position()).append(String.format(Locale.ROOT,
                    " (conviction %.2f)", t.conviction())).append(" - ").append(t.rationale()).append('\n');
        }

        md.append("\n## Evidence\n\n");
        List<Cited> evidence = deduplicate(facts.findings(), facts.summary());
        if (evidence.isEmpty()) {
            md.append("No findings on record for this inquiry.\n");
        }
        Map<String, String> sources = new LinkedHashMap<>();
        for (Cited c : evidence) {
            md.append("- ").append(String.join(", ", c.kinds.stream().map(k -> "**" + k + "**").toList()))
                    .append(" via ").append(String.join(", ", c.services.stream().map(v -> "`" + v + "`").toList()))
                    .append(": ").append(c.text);
            if (!c.cites.isEmpty()) {
                md.append(" (").append(String.join("; ", c.cites.values())).append(')');
            }
            c.entryIds.forEach(id -> md.append(" `").append(id).append('`'));
            md.append('\n');
            for (Source s : c.sources) {
                sources.putIfAbsent(key(s), s.title());
            }
        }

        md.append("\n## Position\n\n");
        if (facts.position().isPresent()) {
            PositionBook p = facts.position().get();
            md.append(String.format(Locale.ROOT, "%s: %d shares over %d fill%s, notional %.2f; last filled by %s for %s.\n",
                    p.ticker(), p.quantity(), p.fills(), p.fills() == 1 ? "" : "s", p.notional(), p.lastFillBy(),
                    p.lastInquiryId()));
        } else {
            md.append("No paper position in ").append(facts.ticker()).append(".\n");
        }

        md.append("\n## Sentiment\n\n");
        if (facts.sentiment().isPresent()) {
            SentimentEstimate s = facts.sentiment().get();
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
        return md.toString();
    }

    /** One evidence line: a text, and every finding that reported it. */
    private static final class Cited {
        final String text;
        final Set<String> kinds = new LinkedHashSet<>();
        final Set<String> services = new LinkedHashSet<>();
        final Map<String, String> cites = new LinkedHashMap<>();
        final List<Source> sources = new ArrayList<>();
        final List<String> entryIds = new ArrayList<>();
        double confidence;

        Cited(String text) {
            this.text = text;
        }
    }

    /**
     * The findings grouped by text, highest confidence first. A filing and its digest carry the same
     * text, so they make one line; the summary, when a service appended it to a finding, is cut from it.
     */
    private static List<Cited> deduplicate(List<Evidence> findings, String summary) {
        Map<String, Cited> byText = new LinkedHashMap<>();
        for (Evidence e : findings) {
            Finding f = e.finding();
            String text = f.text() == null ? "" : f.text();
            if (summary != null && !summary.isBlank()) {
                text = text.replace(summary.strip(), "");
            }
            text = text.replaceAll("\\s+", " ").strip();
            if (text.isEmpty()) {
                continue;
            }
            Cited c = byText.computeIfAbsent(text, Cited::new);
            c.kinds.add(f.kind());
            c.services.add(f.service());
            c.entryIds.add(e.entryId());
            c.confidence = Math.max(c.confidence, f.confidence());
            if (!f.sources().isEmpty()) {
                c.cites.putIfAbsent(key(f.sources().get(0)), cite(f.sources().get(0)));
            }
            c.sources.addAll(f.sources());
        }
        List<Cited> out = new ArrayList<>(byText.values());
        out.sort(Comparator.comparingDouble((Cited c) -> c.confidence).reversed());
        return out;
    }

    private static String key(Source s) {
        return s.url().isBlank() ? "entry:" + s.entryId() : s.url();
    }

    private static String capitalize(String word) {
        return word == null || word.isEmpty() ? "" : word.substring(0, 1).toUpperCase(Locale.ROOT) + word.substring(1);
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
