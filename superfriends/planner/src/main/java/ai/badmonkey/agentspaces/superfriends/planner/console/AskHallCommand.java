package ai.badmonkey.agentspaces.superfriends.planner.console;

import ai.badmonkey.agentspaces.console.CommandContext;
import ai.badmonkey.agentspaces.console.ConsoleCommand;
import ai.badmonkey.agentspaces.superfriends.common.Assets;
import ai.badmonkey.agentspaces.superfriends.common.Recall;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;

/**
 * "Ask the hall": a graph (or vector) query with no model in the loop. Most questions an analyst asks
 * about a dossier are graph queries; the rows come back with their sources.
 */
@Component
public class AskHallCommand implements ConsoleCommand {

    public static final String ID = "ask-hall";
    public static final List<String> QUERIES = List.of("coverage", "timeline", "neighbors", "facts",
            "contradictions", "search");

    private final Assets assets;

    public AskHallCommand(Assets assets) {
        this.assets = Objects.requireNonNull(assets, "assets");
    }

    @Override
    public String id() {
        return ID;
    }

    @Override
    public String title() {
        return "Ask the hall";
    }

    @Override
    public String description() {
        return "Queries the knowledge assets (the graph's named queries, or the vector search) and shows the rows.";
    }

    @Override
    public List<Field> fields() {
        return List.of(Field.select("query", "Query", QUERIES),
                new Field("kind", "Kind (facts, neighbors: company, person, ticker)", Field.Kind.TEXT, List.of(), false),
                Field.text("name", "Name or ticker (search: the text)"));
    }

    @Override
    public Outcome execute(Map<String, String> args, CommandContext ctx) {
        String query = args.getOrDefault("query", "").trim().toLowerCase(Locale.ROOT);
        String kind = args.getOrDefault("kind", "").trim();
        String name = args.getOrDefault("name", "").trim();
        if (name.isEmpty()) {
            return Outcome.failed("name the ticker, entity or text to ask about");
        }
        if (!Recall.graphPresent(assets) && !"search".equals(query)) {
            return Outcome.failed("the graph asset is not on the fleet right now");
        }
        List<Map<String, String>> rows = switch (query) {
            case "coverage" -> assets.coverage(name.toUpperCase(Locale.ROOT));
            case "timeline" -> assets.timeline(name.toUpperCase(Locale.ROOT));
            case "contradictions" -> assets.contradictions(name.toUpperCase(Locale.ROOT));
            case "neighbors" -> assets.neighbors(kind.isEmpty() ? "ticker" : kind, name, 1);
            case "facts" -> assets.facts(kind.isEmpty() ? "company" : kind, name);
            case "search" -> assets.search(name, 8);
            default -> null;
        };
        if (rows == null) {
            return Outcome.failed("unknown query " + query + "; one of " + QUERIES);
        }
        ctx.audit(ID, ctx.operator() + " asked " + query + " " + (kind.isEmpty() ? "" : kind + ":") + name
                + " -> " + rows.size() + " rows");
        return Outcome.ok(render(query, rows));
    }

    static String render(String query, List<Map<String, String>> rows) {
        if (rows.isEmpty()) {
            return query + ": no rows";
        }
        StringBuilder out = new StringBuilder(query).append(": ").append(rows.size()).append(" rows\n");
        for (Map<String, String> row : rows) {
            StringBuilder line = new StringBuilder();
            row.forEach((k, v) -> line.append(line.isEmpty() ? "" : ", ").append(k).append('=').append(v));
            out.append(line).append('\n');
        }
        return out.toString().stripTrailing();
    }
}
