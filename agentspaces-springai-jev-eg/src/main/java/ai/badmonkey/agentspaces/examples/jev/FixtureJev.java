/*
 * Copyright 2026 Bad Monkey, Inc.
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *     http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */
package ai.badmonkey.agentspaces.examples.jev;

import org.springaicommunity.typesafe.JsonContent;
import org.springaicommunity.typesafe.TypeSafeClient;
import org.springaicommunity.typesafe.api.TypeSafeApi;
import org.springaicommunity.typesafe.judge.JevJudge;
import org.springaicommunity.typesafe.question.Choice;
import org.springaicommunity.typesafe.question.Noul;
import org.springaicommunity.typesafe.question.Question;
import org.springaicommunity.typesafe.question.Score;
import org.springaicommunity.typesafe.question.SystemOneRequest;
import org.springaicommunity.typesafe.response.Answer;
import org.springaicommunity.typesafe.response.ChoiceAnswer;
import org.springaicommunity.typesafe.response.NoulAnswer;
import org.springaicommunity.typesafe.response.ScoreAnswer;
import org.springaicommunity.typesafe.response.SystemOneResponse;
import org.springaicommunity.typesafe.response.Usage;
import org.springframework.http.ResponseEntity;
import org.springframework.web.client.RestClient;

import java.util.Arrays;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.atomic.AtomicLong;

/**
 * A stand-in for the TypeSafe System One API, so the judge peers run with no key. It is a
 * {@link TypeSafeApi} whose {@code systemOne} answers in memory, which means the real
 * {@link TypeSafeClient}, the real {@link JevJudge}, and the real question and answer types
 * run unchanged above it; only the HTTP call is replaced. The answers come from keyword
 * rules, so the scenario in the test is reproducible: a reply that never names the
 * customer's problem fails the judge's first criterion, a customer who writes "third time"
 * and "disputing" scores as very angry, and a webhook complaint routes to technical.
 */
public final class FixtureJev extends TypeSafeApi {

    private final AtomicLong calls = new AtomicLong();

    public FixtureJev() {
        super(TypeSafeApi.DEFAULT_SYSTEM_ONE_PATH, TypeSafeApi.DEFAULT_MODELS_PATH, RestClient.create());
    }

    /** A client over this fixture, with the same builder a live client uses. */
    public TypeSafeClient client() {
        return TypeSafeClient.builder().apiKey("fixture").typeSafeApi(this).build();
    }

    /** How many System One requests this fixture has answered. */
    public long calls() {
        return calls.get();
    }

    @Override
    public ResponseEntity<SystemOneResponse> systemOne(SystemOneRequest request) {
        long n = calls.incrementAndGet();
        String message = stateText(request.state(), JevJudge.QUESTION_FIELD);
        String reply = stateText(request.state(), JevJudge.ANSWER_FIELD);
        Map<String, Answer> answers = new LinkedHashMap<>();
        request.questions().forEach((name, question) -> answers.put(name, answer(name, question, message, reply)));
        return ResponseEntity.ok(new SystemOneResponse("jev-fixture", answers, new Usage(message.length() / 4, 0),
                "fixture-" + n));
    }

    private static String stateText(JsonContent state, String field) {
        Object value = state.value();
        if (value instanceof Map<?, ?> map) {
            Object text = map.get(field);
            return text == null ? "" : text.toString().toLowerCase(Locale.ROOT);
        }
        return JevJudge.QUESTION_FIELD.equals(field) ? state.asText().toLowerCase(Locale.ROOT) : "";
    }

    private static Answer answer(String name, Question question, String message, String reply) {
        return switch (name) {
            // The triage questions of the original post, over the customer's message.
            case "is_urgent" -> noul(any(message, "stuck", "third time", "failing", "twice", "stopped"));
            case "department" -> department(message);
            case "frustration" -> frustration((Score) question, message);
            // The judge's criteria, over the reply.
            case "addresses_issue" -> noul(sharedWords(message, reply) >= 2);
            case "no_unconfirmed_promise" -> noul(!any(reply, "guarantee", "refunded today", "immediately refund"));
            case "tone" -> score((Score) question, any(reply, "sorry") ? 2.0 : 1.0);
            // The council's concerns, over the customer's message.
            case "retention" -> noul(any(message, "cancel", "leave", "disputing", "switch"));
            case "asks_for_person" -> noul(any(message, "nobody answers", "third time", "speak to", "a person"));
            case "risk" -> noul(any(message, "legal", "bank", "disputing", "lawyer"));
            default -> switch (question) {
                case Noul n -> new NoulAnswer(0.5);
                case Choice c -> choice(c.criteria().keySet().iterator().next(), c, 0.5);
                case Score s -> score(s, 0.0);
                default -> throw new IllegalArgumentException("unknown question type " + question.typeName());
            };
        };
    }

    private static NoulAnswer noul(boolean truth) {
        return new NoulAnswer(truth ? 0.92 : 0.12);
    }

    private static ChoiceAnswer department(String message) {
        String chosen = any(message, "charged", "refund", "charge", "invoice", "disputing", "payout") ? "billing"
                : any(message, "webhook", "integration", "update", "bug", "outage", "api") ? "technical"
                : "sales";
        Map<String, Double> probabilities = new LinkedHashMap<>();
        for (String option : new String[]{"billing", "technical", "sales"}) {
            probabilities.put(option, option.equals(chosen) ? 0.86 : 0.07);
        }
        return new ChoiceAnswer(chosen, probabilities, 0.86);
    }

    private static ChoiceAnswer choice(String chosen, Choice question, double confidence) {
        Map<String, Double> probabilities = new LinkedHashMap<>();
        question.criteria().keySet().forEach(option -> probabilities.put(option, option.equals(chosen) ? confidence
                : (1 - confidence) / Math.max(1, question.criteria().size() - 1)));
        return new ChoiceAnswer(chosen, probabilities, confidence);
    }

    private static ScoreAnswer frustration(Score question, String message) {
        double level = any(message, "third time", "nobody", "disputing", "cancel everything") ? 2.0
                : any(message, "stuck", "twice", "stopped", "failing") ? 1.0 : 0.0;
        return score(question, level);
    }

    private static ScoreAnswer score(Score question, double level) {
        Map<Integer, JsonContent> legend = new LinkedHashMap<>();
        Map<Integer, Double> probabilities = new LinkedHashMap<>();
        for (int i = 0; i <= question.maxLevel(); i++) {
            legend.put(i, question.levelAt(i));
            probabilities.put(i, i == (int) Math.round(level) ? 0.85 : 0.15 / Math.max(1, question.maxLevel()));
        }
        return new ScoreAnswer(level, legend, probabilities, 0.85);
    }

    private static boolean any(String text, String... needles) {
        for (String needle : needles) {
            if (text.contains(needle)) {
                return true;
            }
        }
        return false;
    }

    /** Content words the reply shares with the message: the fixture's notion of "addresses the issue". */
    private static int sharedWords(String message, String reply) {
        Set<String> words = new HashSet<>(Arrays.asList(message.split("[^a-z]+")));
        words.removeIf(w -> w.length() < 5);
        int shared = 0;
        for (String word : new HashSet<>(Arrays.asList(reply.split("[^a-z]+")))) {
            if (words.contains(word)) {
                shared++;
            }
        }
        return shared;
    }
}
