package ai.badmonkey.agentspaces.superfriends.common;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * A six-slide Marp deck built from a research dossier's sections: Question, Decision and tally, the
 * theses, Key evidence, Risks and Sources. The scripted model answers the deck task with it; it reads
 * the dossier's own headings and copies only the lines under them.
 */
public final class Slides {

    public static final String FRONT_MATTER = "---\nmarp: true\n---\n\n";
    private static final String BREAK = "\n\n---\n\n";
    private static final int KEY_EVIDENCE = 5;
    private static final int SOURCES = 8;
    private static final Pattern INQUIRY = Pattern.compile("Inquiry `([^`]+)`");
    private static final Pattern WINNER = Pattern.compile("^\\*\\*([^*]+)\\*\\*");
    private static final Pattern EVIDENCE_PREFIX = Pattern.compile("^- (?:\\*\\*[^*]+\\*\\*(?:, )?)+ via [^:]+: ");
    private static final Pattern ENTRY_IDS = Pattern.compile("(?: `[^`]+`)+$");
    private static final String[] COUNTS = {"No", "One", "Two", "Three", "Four", "Five", "Six"};

    private Slides() {
    }

    public static String fromDossier(String company, String ticker, String dossier) {
        String question = lineAfter(dossier, "Question: ");
        Matcher inquiry = INQUIRY.matcher(dossier);
        String inquiryId = inquiry.find() ? inquiry.group(1) : "";
        String decision = section(dossier, "Decision");
        List<String> theses = items(section(dossier, "Theses"));
        List<String> evidence = items(section(dossier, "Evidence")).stream().map(Slides::evidenceLine).toList();
        List<String> sources = items(section(dossier, "Sources"));

        List<String> slides = new ArrayList<>();
        String asked = question.isBlank() ? "" : question + "\n\n";
        slides.add("# " + company + " (" + ticker + ")\n\n## Question\n\n" + asked
                + (inquiryId.isBlank() ? "Inquiry on " + company + " (" + ticker + ")." : "Inquiry `" + inquiryId + "`."));
        slides.add("## Decision and tally\n\n" + orNone(decision, "No decision in the dossier."));
        slides.add("## " + (theses.size() < COUNTS.length ? COUNTS[theses.size()] : String.valueOf(theses.size()))
                + (theses.size() == 1 ? " thesis" : " theses") + "\n\n" + orNone(String.join("\n", theses), "No theses in the dossier."));
        List<String> risks = risks(decision, theses, evidence);
        List<String> key = evidence.stream().filter(e -> !risks.contains(e)).limit(KEY_EVIDENCE).toList();
        slides.add("## Key evidence\n\n" + orNone(String.join("\n", key), "No findings in the dossier."));
        slides.add("## Risks\n\n" + orNone(String.join("\n", risks), "The dossier records no dissent and no risk findings."));
        List<String> cited = new ArrayList<>(sources.subList(0, Math.min(SOURCES, sources.size())));
        if (sources.size() > SOURCES) {
            cited.add("- and " + (sources.size() - SOURCES) + " more in the dossier");
        }
        slides.add("## Sources\n\n" + orNone(String.join("\n", cited), "No sources in the dossier."));
        return FRONT_MATTER + String.join(BREAK, slides) + "\n";
    }

    /** The theses that disagree with the decision, then the findings that name a risk. */
    private static List<String> risks(String decision, List<String> theses, List<String> evidence) {
        Matcher m = WINNER.matcher(decision.strip());
        String winner = m.find() ? m.group(1).toLowerCase(Locale.ROOT) : "";
        List<String> out = new ArrayList<>();
        if (!winner.isEmpty()) {
            theses.stream().filter(t -> !t.contains("**: " + winner + " ")).forEach(out::add);
        }
        evidence.stream().filter(e -> e.toLowerCase(Locale.ROOT).contains("risk")).forEach(out::add);
        return out;
    }

    private static String evidenceLine(String line) {
        String text = EVIDENCE_PREFIX.matcher(line).replaceFirst("- ");
        return ENTRY_IDS.matcher(text).replaceFirst("");
    }

    /** The body of a {@code ## heading} section, or empty. */
    static String section(String md, String heading) {
        int at = md.indexOf("## " + heading + "\n");
        if (at < 0 || (at > 0 && md.charAt(at - 1) != '\n')) {
            return "";
        }
        int from = md.indexOf('\n', at);
        int next = md.indexOf("\n## ", from);
        return (next < 0 ? md.substring(from) : md.substring(from, next)).strip();
    }

    private static List<String> items(String body) {
        return body.lines().filter(l -> l.startsWith("- ")).toList();
    }

    private static String lineAfter(String md, String prefix) {
        return md.lines().filter(l -> l.startsWith(prefix)).map(l -> l.substring(prefix.length()).strip())
                .findFirst().orElse("");
    }

    private static String orNone(String body, String none) {
        return body.isBlank() ? none : body;
    }
}
