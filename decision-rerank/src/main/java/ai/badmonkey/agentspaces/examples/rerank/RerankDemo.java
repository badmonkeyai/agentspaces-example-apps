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

import java.io.PrintStream;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.logging.Level;
import java.util.logging.Logger;

/**
 * The demo. Act 1 asks the desk three questions and shows the embedding order,
 * the reranked order and which model scored it, what the guardrails stopped,
 * and the answer. Act 2 takes Gemini's scorer off the fleet and asks again:
 * the lexical peer takes over, and the ranking shows what that costs.
 *
 * <pre>
 *   mvn -q compile exec:java                       # fixtures, no key
 *   GEMINI_API_KEY=... mvn -q compile exec:java    # live gemini-decision-1
 *   ... exec:java -Dexec.args=--no-guardrail       # no policy: see what the planted pages do
 * </pre>
 */
public final class RerankDemo {

    public static final List<String> QUESTIONS = List.of(
            "How long can the crew last on water if the reclaimer breaks down?",
            "Who can authorize venting the greenhouse atmosphere?",
            "What should I do when the solar array alarm sounds during an eclipse pass?");

    /** What one run produced: act 1's turns, the findings, act 2's turn. */
    public record Run(List<RerankFleet.Turn> act1, List<GuardrailFinding> findings, RerankFleet.Turn act2) {
    }

    private RerankDemo() {
    }

    public static void main(String[] args) {
        Logger.getLogger("").setLevel(Level.WARNING);
        Arrays.stream(Logger.getLogger("").getHandlers()).forEach(h -> h.setLevel(Level.WARNING));
        List<String> flags = List.of(args);
        String key = apiKey();
        RerankFleet.Mode mode = key != null && !flags.contains("--fixture")
                ? RerankFleet.Mode.LIVE : RerankFleet.Mode.FIXTURE;
        run(System.out, mode, key, env("GEMINI_CHAT_MODEL", RerankFleet.DEFAULT_CHAT_MODEL),
                !flags.contains("--no-guardrail"));
    }

    public static Run run(PrintStream out, RerankFleet.Mode mode, String key, String chatModel, boolean guard) {
        out.println();
        out.println("decision-rerank: Gemini decision-model reranking on an AgentSpaces fleet");
        out.println("  peers    gemini (holds the key: " + RerankFleet.DECISION_MODEL + " + " + chatModel
                + ")  |  lexical (keyless fallback)  |  desk (asks, holds no key)");
        out.println("  models   " + (mode == RerankFleet.Mode.LIVE
                ? "LIVE Gemini API"
                : "FIXTURES (no GEMINI_API_KEY): fixture-decision stands in for gemini-decision-1"));
        out.println("  policy   " + (guard
                ? "guardrail policy v1 in the 'policy' space: prompt-injection + ranker-steering terms, refuse"
                : "NONE (--no-guardrail): every page goes to the reranker as written"));

        try (RerankFleet fleet = RerankFleet.start(mode, key, chatModel, guard)) {
            out.println("\n=== Act 1: rerank with " + RerankFleet.DECISION_MODEL + " ===");
            List<RerankFleet.Turn> act1 = new ArrayList<>();
            for (String question : QUESTIONS) {
                RerankFleet.Turn turn = fleet.ask(question);
                act1.add(turn);
                print(out, mode, turn);
            }
            List<GuardrailFinding> findings = fleet.findings();
            printFindings(out, findings);

            out.println("\n=== Act 2: Gemini's scorer leaves the fleet; the lexical peer takes over ===");
            fleet.stopGeminiScorer();
            RerankFleet.Turn act2 = fleet.ask(QUESTIONS.get(0));
            print(out, mode, act2);
            return new Run(List.copyOf(act1), findings, act2);
        }
    }

    static void print(PrintStream out, RerankFleet.Mode mode, RerankFleet.Turn turn) {
        String scorers = String.join(", ", turn.scoredBy());
        if (mode == RerankFleet.Mode.FIXTURE && turn.scoredBy().contains(RerankFleet.DECISION_MODEL)) {
            scorers += " [fixture]";
        }
        out.println("\nQ: " + turn.question());
        out.println("  embedding order   " + ranking(turn.embedding(), 5));
        out.println("  reranked by " + scorers
                + (turn.fallbacks().isEmpty() ? "" : "  (fell back: " + String.join("; ", turn.fallbacks()) + ")"));
        out.println("                    " + ranking(turn.reranked(), 5));
        out.println("  to the model      " + (turn.kept().isEmpty() ? "(nothing scored >= 0.4)"
                : String.join(", ", turn.kept())));
        out.println("  A: " + turn.answer().strip().replace("\n", "\n     "));
    }

    static void printFindings(PrintStream out, List<GuardrailFinding> findings) {
        out.println("\nGuardrail findings the scorers wrote to the 'findings' space (read on the desk peer):");
        if (findings.isEmpty()) {
            out.println("  none");
            return;
        }
        findings.stream()
                .map(f -> "  " + f.subject() + "  " + f.check() + "  " + f.action() + "  " + f.detail())
                .distinct()
                .forEach(out::println);
    }

    private static String ranking(List<RerankFleet.Ranked> ranked, int limit) {
        StringBuilder out = new StringBuilder();
        for (int i = 0; i < Math.min(limit, ranked.size()); i++) {
            RerankFleet.Ranked r = ranked.get(i);
            out.append(i == 0 ? "" : "  ").append(i + 1).append(". ").append(r.doc())
                    .append(String.format(Locale.ROOT, " %.2f", r.score()));
        }
        return out.toString();
    }

    public static String apiKey() {
        String key = env("GEMINI_API_KEY", null);
        return key != null ? key : env("GOOGLE_API_KEY", null);
    }

    private static String env(String name, String fallback) {
        String value = System.getenv(name);
        return value == null || value.isBlank() ? fallback : value;
    }
}
