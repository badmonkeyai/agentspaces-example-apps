package ai.badmonkey.agentspaces.superfriends.claude;

import ai.badmonkey.agentspaces.superfriends.common.Scripted;
import org.junit.jupiter.api.Test;

import java.util.Arrays;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

/** The scripted deck, from the prompt the deck service sends. */
class DeckSlidesTest {

    @Test
    void theDeckNeverContainsItsPrompt() {
        String dossier = Report.markdown(DossierFixtures.acme());
        String instruction = Deck.prompt(DossierFixtures.ACME.company(), DossierFixtures.TICKER, DossierFixtures.INQUIRY, dossier);
        String context = "Known relations:\n"
                + "- company:ACME Robotics --ceo--> person:Dana Vale [https://edgar.example/acme/10-K/1A]\n"
                + "- company:ACME Robotics --ceo--> person:Dana Vale [fixture://ACME/entities]\n";
        String deck = Scripted.answer("claude", Scripted.marker("deck", DossierFixtures.TICKER) + context + "\n" + instruction);

        assertThat(deck).doesNotContain(instruction.lines().findFirst().orElseThrow())
                .doesNotContain("Known relations").doesNotContain("research dossier")
                .doesNotContain("--ceo-->");
        assertThat(deck).startsWith("---\nmarp: true\n---\n\n");
        List<String> slides = Arrays.asList(deck.substring("---\nmarp: true\n---\n\n".length()).split("\n---\n"));
        assertThat(slides).hasSize(6);
        assertThat(slides.get(0)).contains("What is the street saying about ACME?");
        assertThat(slides.get(1)).contains("## Decision and tally").contains("**Buy**, 2 to 1");
        assertThat(slides.get(2)).contains("## Three theses").contains("analyst-claude").contains("analyst-gpt");
        assertThat(slides.get(3)).contains("## Key evidence");
        assertThat(slides.get(4)).contains("## Risks").contains("analyst-claude");
        assertThat(slides.get(5)).contains("## Sources").contains("https://edgar.example/acme/10-K/7");
    }
}
