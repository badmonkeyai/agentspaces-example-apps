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

import dev.langchain4j.data.segment.TextSegment;
import dev.langchain4j.model.output.Response;
import dev.langchain4j.model.scoring.ScoringModel;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

/**
 * The keyless fallback reranker: the share of the query's content words a page
 * contains, mapped into [0.01, 0.99] like a decision model's probabilities. It
 * needs no key, no network and no model, and it is exactly the vocabulary
 * matching a decision model improves on, so the demo shows both what fallback
 * buys (the desk keeps answering) and what it costs (the ranking gets worse).
 */
public final class LexicalScoringModel implements ScoringModel {

    public static final String NAME = "lexical-overlap";
    private static final Set<String> STOP = Set.of("a", "an", "the", "and", "or", "of", "to", "in", "on", "at",
            "for", "if", "is", "are", "be", "can", "do", "does", "how", "what", "who", "when", "which", "i",
            "should", "during", "long", "it", "its", "this", "that", "with", "by", "from", "down");

    @Override
    public Response<List<Double>> scoreAll(List<TextSegment> segments, String query) {
        Set<String> terms = terms(query);
        List<Double> scores = new ArrayList<>(segments.size());
        for (TextSegment segment : segments) {
            Set<String> words = terms(segment.text());
            long hits = terms.stream().filter(words::contains).count();
            double share = terms.isEmpty() ? 0 : (double) hits / terms.size();
            scores.add(0.01 + 0.98 * share);
        }
        return Response.from(scores);
    }

    static Set<String> terms(String text) {
        Set<String> terms = new LinkedHashSet<>();
        for (String word : text.toLowerCase(Locale.ROOT).split("[^a-z0-9]+")) {
            if (word.length() < 2 || STOP.contains(word)) {
                continue;
            }
            terms.add(word.endsWith("s") && word.length() > 3 ? word.substring(0, word.length() - 1) : word);
        }
        return terms;
    }
}
