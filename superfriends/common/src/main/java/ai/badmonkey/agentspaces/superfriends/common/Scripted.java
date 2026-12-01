package ai.badmonkey.agentspaces.superfriends.common;

import ai.badmonkey.agentspaces.superfriends.wire.Hall;

import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * The level-0 model. Every prompt a service sends carries a task marker on its first line,
 * {@code [task:<name> ticker:<TICKER>]}, and the scripted model answers from the fixture for that
 * task and ticker. A real model ignores the marker. One class answers for all three vendors, with
 * the vendor's persona deciding the thesis, so the quorum at level 0 still splits the way the
 * plan says it does: Grok reads the street, GPT reads the numbers, Claude reads the risks.
 *
 * <p>Tasks: {@code thesis}, {@code sentiment}, {@code summarize}, {@code digest}, {@code report},
 * {@code deck}, {@code entity}, {@code plan}, {@code chat}. The structured answers are JSON with
 * exactly the fields the services' records expect.
 */
public final class Scripted {

    public static final String MARKER = "[task:";
    private static final Pattern TASK = Pattern.compile("\\[task:([a-z-]+)(?:\\s+ticker:([A-Za-z0-9.]+))?\\]");

    private Scripted() {
    }

    /** The marker a service puts at the top of its prompt. */
    public static String marker(String task, String ticker) {
        return "[task:" + task + " ticker:" + ticker + "]\n";
    }

    public static String strip(String prompt) {
        return TASK.matcher(prompt).replaceFirst("").strip();
    }

    /** The scripted answer for a prompt, as the given vendor ({@code grok}, {@code gpt}, {@code claude}). */
    public static String answer(String vendor, String prompt) {
        Matcher m = TASK.matcher(prompt == null ? "" : prompt);
        if (!m.find()) {
            return "(" + vendor + ") " + firstLine(prompt);
        }
        String task = m.group(1);
        String ticker = m.group(2) == null ? "ACME" : m.group(2);
        Fixture f = Fixtures.of(ticker);
        return switch (task) {
            case "thesis" -> thesis(vendor, f);
            case "sentiment" -> sentiment(f);
            case "summarize" -> summarize(vendor, f);
            case "digest" -> digest(f);
            case "entity" -> entity(f);
            case "report" -> report(vendor, f, prompt);
            case "deck" -> deck(f, prompt);
            case "plan" -> "{\"services\":[\"x-search\",\"filings\",\"entity-lookup\"]}";
            default -> "(" + vendor + ") " + firstLine(strip(prompt));
        };
    }

    /** The vendor persona's position on a ticker. */
    public static String position(String vendor, Fixture f) {
        switch (vendor.toLowerCase(Locale.ROOT)) {
            case "grok": {
                double s = f.averagePostSentiment();
                return s > 0.25 ? Hall.BUY : s < -0.25 ? Hall.SELL : Hall.HOLD;
            }
            case "gpt": {
                Fixture.Fundamentals fu = f.fundamentals();
                if (fu.debtToEquity() > 2.0) {
                    return Hall.SELL;
                }
                return fu.pe() < 20 && fu.revenueGrowth() > 0.15 ? Hall.BUY : Hall.HOLD;
            }
            default: {
                if (f.riskFactors() >= 3 && f.options().impliedVolatility() > 0.6) {
                    return Hall.SELL;
                }
                return f.riskFactors() >= 2 ? Hall.HOLD : Hall.BUY;
            }
        }
    }

    public static String thesis(String vendor, Fixture f) {
        String position = position(vendor, f);
        String rationale = switch (vendor.toLowerCase(Locale.ROOT)) {
            case "grok" -> String.format(Locale.ROOT,
                    "Street sentiment on %s averages %.2f over %d recent posts and mentions are running %.1fx the prior day.",
                    f.ticker(), f.averagePostSentiment(), f.posts().size(), f.buzz().velocity());
            case "gpt" -> String.format(Locale.ROOT,
                    "%s trades at %.0fx earnings with %.0f%% revenue growth, %.0f%% gross margin and debt to equity of %.1f.",
                    f.ticker(), f.fundamentals().pe(), f.fundamentals().revenueGrowth() * 100,
                    f.fundamentals().grossMargin() * 100, f.fundamentals().debtToEquity());
            default -> String.format(Locale.ROOT,
                    "The 10-K names %d material risk factors (%s) and implied volatility is %.0f%% into earnings on %s.",
                    f.riskFactors(), String.join("; ", f.riskNotes()), f.options().impliedVolatility() * 100,
                    f.nextEarnings());
        };
        double conviction = switch (position) {
            case Hall.BUY -> 0.7;
            case Hall.SELL -> 0.65;
            default -> 0.55;
        };
        return "{\"position\":\"" + position + "\",\"rationale\":\"" + escape(rationale) + "\",\"conviction\":"
                + conviction + "}";
    }

    public static String sentiment(Fixture f) {
        return String.format(Locale.ROOT, "{\"score\":%.2f,\"sample\":%d}", f.averagePostSentiment(), f.posts().size());
    }

    public static String summarize(String vendor, Fixture f) {
        return f.company() + " (" + f.ticker() + ") is a " + f.sector() + " company based in " + f.hq()
                + ", led by " + f.ceo() + "; next earnings " + f.nextEarnings() + ".";
    }

    public static String digest(Fixture f) {
        StringBuilder claims = new StringBuilder("{\"claims\":[");
        for (int i = 0; i < f.filings().size(); i++) {
            Fixture.Filing filing = f.filings().get(i);
            if (i > 0) {
                claims.append(',');
            }
            claims.append("{\"claim\":\"").append(escape(filing.section() + ": " + filing.excerpt()))
                    .append("\",\"source\":\"").append(escape(filing.url())).append("\"}");
        }
        return claims.append("]}").toString();
    }

    public static String entity(Fixture f) {
        StringBuilder out = new StringBuilder("{\"entities\":[");
        out.append("{\"kind\":\"company\",\"name\":\"").append(escape(f.company())).append("\"}");
        for (Fixture.Person p : f.people()) {
            out.append(",{\"kind\":\"person\",\"name\":\"").append(escape(p.name())).append("\",\"role\":\"")
                    .append(escape(p.role())).append("\"}");
        }
        return out.append("]}").toString();
    }

    public static String report(String vendor, Fixture f, String prompt) {
        return "# " + f.company() + " (" + f.ticker() + "): research dossier\n\n"
                + "## Summary\n\n" + summarize(vendor, f) + "\n\n"
                + "## Evidence considered\n\n" + strip(prompt) + "\n";
    }

    public static String deck(Fixture f, String prompt) {
        return "---\nmarp: true\n---\n\n# " + f.company() + " (" + f.ticker() + ")\n\n---\n\n## What the hall found\n\n"
                + strip(prompt) + "\n\n---\n\n## Next earnings\n\n" + f.nextEarnings() + "\n";
    }

    private static String firstLine(String s) {
        if (s == null || s.isBlank()) {
            return "";
        }
        int nl = s.indexOf('\n');
        return nl < 0 ? s : s.substring(0, nl);
    }

    public static String escape(String s) {
        return s.replace("\\", "\\\\").replace("\"", "\\\"").replace("\n", " ");
    }
}
