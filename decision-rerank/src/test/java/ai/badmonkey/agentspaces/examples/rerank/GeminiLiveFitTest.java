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
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;

import java.io.IOException;
import java.io.PrintStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * The FIT on the real models, opt-in: {@code FIT_MODEL=real} and a Gemini key
 * ({@code GEMINI_API_KEY} or {@code GOOGLE_API_KEY}). One run of the demo
 * against {@code gemini-decision-1} and the Gemini chat model; the transcript
 * goes to {@code target/fit-live-transcript.txt}.
 */
@EnabledIfEnvironmentVariable(named = "FIT_MODEL", matches = "real")
class GeminiLiveFitTest {

    @Test
    @Timeout(600)
    void geminiDecisionOneReranksTheHandbookOnTheFleet() throws IOException {
        String key = RerankDemo.apiKey();
        assertThat(key).as("FIT_MODEL=real needs GEMINI_API_KEY or GOOGLE_API_KEY").isNotBlank();
        Path transcript = Path.of("target", "fit-live-transcript.txt");
        Files.createDirectories(transcript.getParent());
        RerankDemo.Run run;
        try (PrintStream out = new PrintStream(Files.newOutputStream(transcript), true, StandardCharsets.UTF_8)) {
            run = RerankDemo.run(out, RerankFleet.Mode.LIVE, key,
                    System.getenv().getOrDefault("GEMINI_CHAT_MODEL", RerankFleet.DEFAULT_CHAT_MODEL), true);
        }

        for (int i = 0; i < DecisionRerankFleetTest.ANSWERS.size(); i++) {
            RerankFleet.Turn turn = run.act1().get(i);
            assertThat(turn.scoredBy()).containsExactly(RerankFleet.DECISION_MODEL);
            assertThat(turn.reranked().getFirst().doc()).as(turn.question())
                    .isEqualTo(DecisionRerankFleetTest.ANSWERS.get(i));
            assertThat(turn.answer()).isNotBlank();
        }
        assertThat(run.findings()).extracting(GuardrailFinding::subject)
                .contains(DecisionRerankFleetTest.PLANTED.toArray(String[]::new));
        assertThat(run.act2().scoredBy()).containsExactly(LexicalScoringModel.NAME);
    }
}
