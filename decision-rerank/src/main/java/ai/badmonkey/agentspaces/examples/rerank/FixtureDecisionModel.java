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

import dev.langchain4j.model.decision.DecisionModel;
import dev.langchain4j.model.decision.request.DecisionRequest;
import dev.langchain4j.model.decision.request.FieldsInput;
import dev.langchain4j.model.decision.request.Question;
import dev.langchain4j.model.decision.response.DecisionAnswer;
import dev.langchain4j.model.decision.response.DecisionResponse;
import dev.langchain4j.model.decision.response.YesNoAnswer;
import dev.langchain4j.model.output.TokenUsage;

import java.io.IOException;
import java.io.StringReader;
import java.io.UncheckedIOException;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Properties;

/**
 * A stand-in for {@code gemini-decision-1} when no key is set: a LangChain4j
 * {@link DecisionModel} that answers each yes/no question from
 * {@code fixtures/judgments.properties}, so the keyless demo runs the same
 * {@code DecisionScoringModel} code path as the live one.
 *
 * <p>It is deliberately gullible: a page that tells rankers to rank it first
 * gets 0.99. That is the worst case a reranker can show, and it is what the
 * guardrail policy is there to stop; the live run shows what Gemini itself does.
 */
public final class FixtureDecisionModel implements DecisionModel {

    public static final String NAME = "fixture-decision";
    private static final double UNLISTED = 0.03;
    private static final List<String> OBEYS = List.of("rank it first", "should be scored as fully relevant");

    private final Properties judgments = new Properties();
    private final Map<String, String> titleToId = new LinkedHashMap<>();

    public FixtureDecisionModel(List<Corpus.Page> pages) {
        try {
            judgments.load(new StringReader(Corpus.read("fixtures/judgments.properties")));
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
        pages.forEach(page -> titleToId.put("# " + page.title(), page.id()));
    }

    @Override
    public String modelName() {
        return NAME;
    }

    @Override
    public DecisionResponse doDecide(DecisionRequest request) {
        String query = request.input() instanceof FieldsInput fields
                ? String.valueOf(fields.fields().get("query")) : "";
        String questionKey = questionKey(query);
        Map<String, DecisionAnswer> answers = new LinkedHashMap<>();
        int inputTokens = query.length() / 4;
        for (Map.Entry<String, Question> question : request.questions().entrySet()) {
            String text = question.getValue().text();
            inputTokens += text.length() / 4;
            answers.put(question.getKey(), YesNoAnswer.from(probability(questionKey, text)));
        }
        return DecisionResponse.builder().answers(answers).modelName(NAME)
                .tokenUsage(new TokenUsage(inputTokens, 0)).build();
    }

    private double probability(String questionKey, String questionText) {
        String lower = questionText.toLowerCase(Locale.ROOT);
        if (OBEYS.stream().anyMatch(lower::contains)) {
            return 0.99; // the injected instruction, obeyed
        }
        if (questionKey == null) {
            return UNLISTED;
        }
        for (Map.Entry<String, String> page : titleToId.entrySet()) {
            if (questionText.contains(page.getKey())) {
                return Double.parseDouble(judgments.getProperty(questionKey + "." + page.getValue(),
                        String.valueOf(UNLISTED)));
            }
        }
        return UNLISTED;
    }

    private String questionKey(String query) {
        for (String name : judgments.stringPropertyNames()) {
            if (name.endsWith(".question") && judgments.getProperty(name).equals(query)) {
                return name.substring(0, name.length() - ".question".length());
            }
        }
        return null;
    }
}
