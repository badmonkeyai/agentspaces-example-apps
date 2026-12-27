package ai.badmonkey.agentspaces.superfriends.common;

import ai.badmonkey.agentspaces.superfriends.wire.Hall;

import java.time.Duration;
import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;

/**
 * "Ask the graph first": the context a service or an analyst passes to its model before calling it,
 * assembled from both assets, and the coverage check the chair uses to skip a service whose
 * knowledge is still fresh.
 */
public final class Recall {

    private Recall() {
    }

    /** A text block of what the fleet already knows about a ticker; empty when neither asset answers. */
    public static String context(Assets assets, String ticker, String question) {
        StringBuilder out = new StringBuilder();
        List<Map<String, String>> timeline = assets.timeline(ticker);
        if (!timeline.isEmpty()) {
            out.append("Known timeline for ").append(ticker).append(":\n");
            for (Map<String, String> row : timeline.subList(0, Math.min(12, timeline.size()))) {
                out.append("- ").append(row.getOrDefault("asOf", "")).append(' ')
                        .append(row.getOrDefault("kind", "")).append(": ").append(row.getOrDefault("text", ""))
                        .append(" [").append(row.getOrDefault("source", "")).append("]\n");
            }
        }
        List<Map<String, String>> neighbors = assets.neighbors("ticker", ticker, 2);
        if (!neighbors.isEmpty()) {
            out.append("Known relations:\n");
            // One line per relation, with every source that reported it.
            Map<String, Set<String>> relations = new LinkedHashMap<>();
            for (Map<String, String> row : neighbors) {
                String relation = row.getOrDefault("subject", "") + " --" + row.getOrDefault("predicate", "") + "--> "
                        + row.getOrDefault("object", "");
                relations.computeIfAbsent(relation, r -> new LinkedHashSet<>()).add(row.getOrDefault("source", ""));
            }
            relations.entrySet().stream().limit(12).forEach(r -> out.append("- ").append(r.getKey())
                    .append(" [").append(String.join(", ", r.getValue())).append("]\n"));
        }
        List<Map<String, String>> contradictions = assets.contradictions(ticker);
        if (!contradictions.isEmpty()) {
            out.append("Contradictions on record:\n");
            for (Map<String, String> row : contradictions.subList(0, Math.min(6, contradictions.size()))) {
                out.append("- ").append(row.getOrDefault("a", "")).append(" vs ").append(row.getOrDefault("b", ""))
                        .append('\n');
            }
        }
        if (question != null && !question.isBlank()) {
            List<Map<String, String>> passages = assets.search(question, 4, Assets.tickerFilter(ticker));
            if (!passages.isEmpty()) {
                out.append("Passages that read like the question:\n");
                for (Map<String, String> row : passages) {
                    out.append("- ").append(row.getOrDefault("text", "")).append('\n');
                }
            }
        }
        return out.toString();
    }

    /**
     * The gather services whose knowledge about the ticker is newer than {@code maxAge}, from the graph's
     * {@code coverage} answer (rows of {@code service, findings, newest}). Empty when the graph is absent.
     */
    public static Set<String> freshServices(Assets assets, String ticker, Duration maxAge, Instant now) {
        Set<String> fresh = new TreeSet<>();
        for (Map<String, String> row : assets.coverage(ticker)) {
            String service = row.get("service");
            String newest = row.get("newest");
            int findings = parseInt(row.get("findings"));
            if (service == null || newest == null || findings <= 0) {
                continue;
            }
            try {
                if (Duration.between(Instant.parse(newest), now).compareTo(maxAge) <= 0) {
                    fresh.add(service);
                }
            } catch (RuntimeException ignored) {
                // an unparseable timestamp is not fresh
            }
        }
        return fresh;
    }

    public static boolean graphPresent(Assets assets) {
        return assets.available(Hall.ASSET_GRAPH);
    }

    private static int parseInt(String s) {
        try {
            return s == null ? 0 : Integer.parseInt(s.trim());
        } catch (NumberFormatException e) {
            return 0;
        }
    }
}
