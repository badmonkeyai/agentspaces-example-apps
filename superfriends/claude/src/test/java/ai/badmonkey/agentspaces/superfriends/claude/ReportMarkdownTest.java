package ai.badmonkey.agentspaces.superfriends.claude;

import org.junit.jupiter.api.Test;

import static ai.badmonkey.agentspaces.superfriends.claude.DossierFixtures.MDA;
import static ai.badmonkey.agentspaces.superfriends.claude.DossierFixtures.RISK;
import static ai.badmonkey.agentspaces.superfriends.claude.DossierFixtures.SUMMARY;
import static org.assertj.core.api.Assertions.assertThat;

/** The dossier's Markdown, rendered from the hall's records without a fleet. */
class ReportMarkdownTest {

    @Test
    void theDossierLeadsWithTheDecision() {
        String md = Report.markdown(DossierFixtures.acme());
        int firstSection = md.indexOf("\n## ");
        assertThat(md.substring(firstSection + 1)).startsWith("## Decision\n");
        String decision = section(md, "Decision");
        assertThat(decision).contains("**Buy**, 2 to 1").contains("buy=2, hold=1, sell=0")
                .contains("analyst-claude: hold")
                .contains("Paper fill: 100 ACME")
                .contains("fictional fixture data");
    }

    @Test
    void theEvidenceListsEachTextOnceAndLeavesTheSummaryToItsSection() {
        String md = Report.markdown(DossierFixtures.acme());
        assertThat(occurrences(md, MDA)).as("the 10-K MD&A text").isEqualTo(1);
        assertThat(occurrences(md, RISK)).as("the 10-K risk text").isEqualTo(1);
        assertThat(occurrences(md, SUMMARY)).as("the summary").isEqualTo(1);
        assertThat(section(md, "Summary")).contains(SUMMARY);
        String evidence = section(md, "Evidence");
        assertThat(evidence).contains("`filings`, `document-digest`").contains("ACME fundamentals: P/E 18.0")
                .contains("ACME options: implied volatility 48%");
        assertThat(evidence.lines().filter(l -> l.startsWith("- ")).count()).isEqualTo(5);
    }

    static String section(String md, String heading) {
        int at = md.indexOf("\n## " + heading + "\n");
        assertThat(at).as("section %s", heading).isGreaterThanOrEqualTo(0);
        int from = md.indexOf('\n', at + 1);
        int next = md.indexOf("\n## ", from);
        return next < 0 ? md.substring(from) : md.substring(from, next);
    }

    private static int occurrences(String text, String part) {
        int n = 0;
        for (int at = text.indexOf(part); at >= 0; at = text.indexOf(part, at + part.length())) {
            n++;
        }
        return n;
    }
}
