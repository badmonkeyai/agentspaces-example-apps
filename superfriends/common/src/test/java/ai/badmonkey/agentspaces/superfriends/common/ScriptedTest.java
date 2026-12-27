package ai.badmonkey.agentspaces.superfriends.common;

import ai.badmonkey.agentspaces.superfriends.wire.Hall;
import com.fasterxml.jackson.databind.JsonNode;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class ScriptedTest {

    @Test
    void fixturesLoad() {
        Fixture acme = Fixtures.of("ACME");
        assertThat(acme.company()).isEqualTo("ACME Robotics");
        assertThat(acme.relations()).hasSize(7);
        assertThat(Fixtures.of("ZZZZ").company()).isEqualTo("ZZZZ Corp");
    }

    @Test
    void theThreePersonasSplitOnAcme() {
        assertThat(Scripted.position("grok", Fixtures.of("ACME"))).isEqualTo(Hall.BUY);
        assertThat(Scripted.position("gpt", Fixtures.of("ACME"))).isEqualTo(Hall.BUY);
        assertThat(Scripted.position("claude", Fixtures.of("ACME"))).isEqualTo(Hall.HOLD);
    }

    @Test
    void theThreePersonasSplitOnNimbus() {
        assertThat(Scripted.position("grok", Fixtures.of("NIMBUS"))).isEqualTo(Hall.HOLD);
        assertThat(Scripted.position("gpt", Fixtures.of("NIMBUS"))).isEqualTo(Hall.SELL);
        assertThat(Scripted.position("claude", Fixtures.of("NIMBUS"))).isEqualTo(Hall.SELL);
    }

    @Test
    void markersDriveTheAnswers() {
        JsonNode thesis = Json.object(Scripted.answer("claude", Scripted.marker("thesis", "ACME") + "What is your position?"));
        assertThat(Json.text(thesis, "position", "")).isEqualTo(Hall.HOLD);
        assertThat(Json.number(thesis, "conviction", 0)).isGreaterThan(0.5);
        JsonNode sentiment = Json.object(Scripted.answer("grok", Scripted.marker("sentiment", "NIMBUS") + "Score these posts"));
        assertThat(Json.number(sentiment, "score", 1)).isLessThan(0);
        assertThat(Scripted.answer("gpt", "no marker here")).startsWith("(gpt)");
        assertThat(Scripted.strip(Scripted.marker("report", "ACME") + "body")).isEqualTo("body");
    }

    @Test
    void theSummaryChoosesAOrAn() {
        assertThat(Scripted.answer("claude", Scripted.marker("summarize", "ACME") + "Summarize ACME"))
                .startsWith("ACME Robotics (ACME) is an industrial automation company");
        assertThat(Scripted.withArticle("cloud infrastructure")).isEqualTo("a cloud infrastructure");
        assertThat(Scripted.withArticle("unknown")).isEqualTo("an unknown");
        assertThat(Scripted.withArticle("utility")).isEqualTo("a utility");
        assertThat(Scripted.withArticle("hourly")).isEqualTo("an hourly");
    }
}
