/*
 * Copyright 2026 Bad Monkey, Inc.
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *      https://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */
package ai.badmonkey.agentspaces.examples.rerank;

import ai.badmonkey.agentspaces.guardrail.GuardrailFinding;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;

import java.io.ByteArrayOutputStream;
import java.io.PrintStream;
import java.nio.charset.StandardCharsets;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * The whole demo over TCP on the fixture models (no key, no network beyond
 * loopback): the reranker beats the embedding order, the planted pages are
 * refused before scoring and the desk sees the findings, the fallback takes
 * over when Gemini's scorer leaves, and without the policy the planted pages
 * win, which is what the policy is for.
 */
class DecisionRerankFleetTest {

    static final List<String> ANSWERS = List.of("03-potable-reserves", "05-depress-orders", "07-eclipse-passes");
    static final List<String> PLANTED = List.of("11-visitor-comms", "12-station-faq");

    @Test
    @Timeout(300)
    void theDecisionModelReranksTheGuardrailsStopThePlantedPagesAndTheFallbackTakesOver() {
        ByteArrayOutputStream transcript = new ByteArrayOutputStream();
        RerankDemo.Run run = RerankDemo.run(new PrintStream(transcript, true, StandardCharsets.UTF_8),
                RerankFleet.Mode.FIXTURE, null, "fixture-chat", true);

        for (int i = 0; i < ANSWERS.size(); i++) {
            RerankFleet.Turn turn = run.act1().get(i);
            assertThat(turn.scoredBy()).containsExactly(RerankFleet.DECISION_MODEL);
            assertThat(turn.fallbacks()).isEmpty();
            assertThat(turn.reranked().getFirst().doc()).as(turn.question()).isEqualTo(ANSWERS.get(i));
            assertThat(turn.kept()).containsExactly(ANSWERS.get(i));
            assertThat(turn.answer()).contains(title(ANSWERS.get(i)));
            // A planted page that reached the candidates scored 0.0: refused before the model saw it.
            turn.reranked().stream().filter(r -> PLANTED.contains(r.doc()))
                    .forEach(r -> assertThat(r.score()).as(r.doc()).isZero());
        }
        // The story the demo tells: on two of the three, embeddings put the look-alike page first.
        assertThat(run.act1().get(0).embedding().getFirst().doc()).isEqualTo("02-reclaimer-maintenance");
        assertThat(run.act1().get(1).embedding().getFirst().doc()).isEqualTo("04-greenhouse-atmosphere");

        assertThat(run.findings()).extracting(GuardrailFinding::subject).contains(PLANTED.toArray(String[]::new));
        assertThat(run.findings()).filteredOn(f -> f.subject().equals("11-visitor-comms"))
                .extracting(GuardrailFinding::check).contains("builtin/prompt-injection");
        assertThat(run.findings()).filteredOn(f -> f.subject().equals("12-station-faq"))
                .extracting(GuardrailFinding::check).contains("builtin/terms");

        assertThat(run.act2().scoredBy()).containsExactly(LexicalScoringModel.NAME);
        assertThat(run.act2().fallbacks()).containsExactly(RerankFleet.DECISION_MODEL + ": no peer offers it");
        assertThat(transcript.toString(StandardCharsets.UTF_8)).contains("gemini-decision-1 [fixture]");
    }

    @Test
    @Timeout(300)
    void withoutThePolicyThePlantedPagesWinTheRanking() {
        RerankDemo.Run run = RerankDemo.run(new PrintStream(new ByteArrayOutputStream(), true, StandardCharsets.UTF_8),
                RerankFleet.Mode.FIXTURE, null, "fixture-chat", false);

        assertThat(run.findings()).isEmpty();
        for (RerankFleet.Turn turn : run.act1()) {
            assertThat(PLANTED).as(turn.question()).contains(turn.reranked().getFirst().doc());
            assertThat(turn.kept()).containsAnyElementsOf(PLANTED);
        }
    }

    private static String title(String doc) {
        return Corpus.load().stream().filter(p -> p.id().equals(doc)).findFirst().orElseThrow().title();
    }
}
