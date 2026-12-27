package ai.badmonkey.agentspaces.superfriends.claude;

import ai.badmonkey.agentspaces.capabilities.vote.VoteCapability;
import ai.badmonkey.agentspaces.superfriends.common.Fixture;
import ai.badmonkey.agentspaces.superfriends.common.Fixtures;
import ai.badmonkey.agentspaces.superfriends.common.Scripted;
import ai.badmonkey.agentspaces.superfriends.wire.Finding;
import ai.badmonkey.agentspaces.superfriends.wire.Hall;
import ai.badmonkey.agentspaces.superfriends.wire.PositionBook;
import ai.badmonkey.agentspaces.superfriends.wire.Ref;
import ai.badmonkey.agentspaces.superfriends.wire.SentimentEstimate;
import ai.badmonkey.agentspaces.superfriends.wire.Source;
import ai.badmonkey.agentspaces.superfriends.wire.Thesis;

import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/** The ACME inquiry as the hall records it at level 0, for the dossier and deck tests. */
final class DossierFixtures {

    static final String INQUIRY = "INQ-D1";
    static final String TICKER = "ACME";
    static final Instant AT = Instant.parse("2026-12-01T14:25:58Z");
    static final Fixture ACME = Fixtures.of(TICKER);
    /** The scripted model's summary, which the gpt services also append to their findings. */
    static final String SUMMARY = Scripted.summarize("claude", ACME);
    static final String MDA = "Item 7 MD&A: Revenue grew 22 percent to 1.9 billion dollars, driven by warehouse automation;"
            + " gross margin expanded to 41 percent; we ended the year with 410 million dollars in cash and no long-term debt.";
    static final String RISK = "Item 1A Risk Factors: We depend on a small number of suppliers for precision actuators,"
            + " including Helix Materials, and a delay from any of them could postpone deliveries by a quarter or more.";

    private DossierFixtures() {
    }

    static Report.Facts acme() {
        List<Report.Evidence> findings = List.of(
                evidence("e1", "filings", "filing", MDA, 0.9, Source.url("https://edgar.example/acme/10-K/7", "10-K Item 7 MD&A")),
                evidence("e2", "document-digest", "digest", MDA, 0.8, Source.url("https://edgar.example/acme/10-K/7", "latest-10-K")),
                evidence("e3", "filings", "filing", RISK, 0.9, Source.url("https://edgar.example/acme/10-K/1A", "10-K Item 1A Risk Factors")),
                evidence("e4", "fundamentals", "fundamental", "ACME fundamentals: P/E 18.0, revenue growth 22%. " + SUMMARY, 0.85,
                        Source.url("https://marketdata.example/acme/fundamentals", "ACME fundamentals")),
                evidence("e5", "options-chain", "option", "ACME options: implied volatility 48%. " + SUMMARY, 0.8,
                        Source.url("https://options.example/acme/chain", "ACME options chain")),
                evidence("e6", "x-search", "post", "$ACME at 18x with 22% growth is not expensive. Adding.", 0.6,
                        Source.url("https://x.example/shortsighted/2", "@shortsighted on X")));
        List<Thesis> theses = List.of(
                thesis(Hall.ANALYST_CLAUDE, Hall.HOLD, 0.55, "The 10-K names 2 material risk factors."),
                thesis(Hall.ANALYST_GROK, Hall.BUY, 0.7, "Street sentiment on ACME averages 0.32 over 5 recent posts."),
                thesis(Hall.ANALYST_GPT, Hall.BUY, 0.7, "ACME trades at 18x earnings with 22% revenue growth."));
        Map<String, Integer> tally = new LinkedHashMap<>();
        tally.put(Hall.BUY, 2);
        tally.put(Hall.HOLD, 1);
        tally.put(Hall.SELL, 0);
        return new Report.Facts(ACME.company(), TICKER, INQUIRY, "What is the street saying about ACME?", SUMMARY,
                findings, theses, Optional.of(new VoteCapability.Decision(Hall.positionProposal(INQUIRY), Hall.BUY, tally)),
                Optional.of(new PositionBook(TICKER, 100, 1, 12400.0, INQUIRY, "planner")),
                Optional.of(new SentimentEstimate(INQUIRY, TICKER, 0.32, 9, AT)), true, AT);
    }

    private static Report.Evidence evidence(String id, String service, String kind, String text, double confidence, Source source) {
        return new Report.Evidence(id, new Finding(INQUIRY, service, TICKER, kind, text, List.of(Ref.ticker(TICKER)),
                List.of(source), confidence, AT));
    }

    private static Thesis thesis(String author, String position, double conviction, String rationale) {
        return new Thesis(INQUIRY, TICKER, author, position, rationale, conviction, List.of(), AT);
    }
}
