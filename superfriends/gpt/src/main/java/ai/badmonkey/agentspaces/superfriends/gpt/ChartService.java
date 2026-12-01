package ai.badmonkey.agentspaces.superfriends.gpt;

import ai.badmonkey.agentspaces.agent.AgentSpaces;
import ai.badmonkey.agentspaces.agent.Tagged;
import ai.badmonkey.agentspaces.agent.annotation.SpaceTake;
import ai.badmonkey.agentspaces.spring.SpaceAgent;
import ai.badmonkey.agentspaces.superfriends.common.Assets;
import ai.badmonkey.agentspaces.superfriends.common.Fixture;
import ai.badmonkey.agentspaces.superfriends.common.Fixtures;
import ai.badmonkey.agentspaces.superfriends.common.Recall;
import ai.badmonkey.agentspaces.superfriends.common.Swarm;
import ai.badmonkey.agentspaces.superfriends.common.Tags;
import ai.badmonkey.agentspaces.superfriends.wire.Chart;
import ai.badmonkey.agentspaces.superfriends.wire.ChartRequest;
import ai.badmonkey.agentspaces.superfriends.wire.Hall;

import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.List;
import java.util.Locale;

/**
 * The chart service (report phase): the fixture's closing prices as an SVG polyline with a
 * title, returned as a {@link Chart} into {@code reports}. The SVG is also published to the content
 * swarm as {@code chart.svg}, announced with an {@code Artifact}, for the inquiry's file pack.
 */
@SpaceAgent(name = "chart", description = "Renders a ticker's recent closing prices as an SVG line chart",
        goals = {"chart"})
public class ChartService {

    static final String NAME = "chart";
    private static final int W = 640;
    private static final int H = 320;
    private static final int PAD = 40;

    private final HallModel model;
    private final Assets assets;
    private final AgentSpaces spaces;

    public ChartService(HallModel model, Assets assets, AgentSpaces spaces) {
        this.model = model;
        this.assets = assets;
        this.spaces = spaces;
    }

    @SpaceTake(space = Hall.TASKS, lease = "5m", pollTimeout = "300ms", resultSpace = Hall.REPORTS,
            resultLease = "30d", description = "An SVG line chart of recent closes, titled")
    public Tagged<Chart> chart(ChartRequest request) {
        String ticker = request.ticker();
        Fixture f = Fixtures.of(ticker);
        String context = Recall.context(assets, ticker, null);
        String caption = model.ask("summarize", ticker, request.inquiryId(), context,
                "Write a one-line caption for a price chart of " + ticker + ".");
        String title = String.format(Locale.ROOT, "%s (%s): last %d closes, %.0f to %.0f", f.company(), ticker,
                f.prices().size(), f.prices().isEmpty() ? 0 : f.prices().get(0), f.lastPrice());
        String svg = svg(title, caption, f.prices());
        Swarm.announce(spaces.group(Hall.GROUP), request.inquiryId(), ticker, Hall.ARTIFACT_CHART, "chart.svg",
                "image/svg+xml", svg.getBytes(StandardCharsets.UTF_8), GptConfig.PEER);
        return Tagged.of(new Chart(request.inquiryId(), ticker, title, svg, Instant.now()),
                Tags.of(request.inquiryId(), ticker, NAME));
    }

    static String svg(String title, String caption, List<Double> prices) {
        double min = prices.stream().mapToDouble(Double::doubleValue).min().orElse(0);
        double max = prices.stream().mapToDouble(Double::doubleValue).max().orElse(1);
        double span = max - min == 0 ? 1 : max - min;
        StringBuilder points = new StringBuilder();
        for (int i = 0; i < prices.size(); i++) {
            double x = prices.size() == 1 ? W / 2.0 : PAD + (W - 2.0 * PAD) * i / (prices.size() - 1);
            double y = H - PAD - (H - 2.0 * PAD) * (prices.get(i) - min) / span;
            points.append(String.format(Locale.ROOT, "%.1f,%.1f ", x, y));
        }
        return "<svg xmlns=\"http://www.w3.org/2000/svg\" width=\"" + W + "\" height=\"" + H + "\" viewBox=\"0 0 "
                + W + " " + H + "\" role=\"img\" aria-label=\"" + escape(title) + "\">\n"
                + "  <title>" + escape(title) + "</title>\n"
                + "  <rect width=\"100%\" height=\"100%\" fill=\"#ffffff\"/>\n"
                + "  <text x=\"" + PAD + "\" y=\"24\" font-family=\"sans-serif\" font-size=\"16\" fill=\"#222\">"
                + escape(title) + "</text>\n"
                + "  <line x1=\"" + PAD + "\" y1=\"" + (H - PAD) + "\" x2=\"" + (W - PAD) + "\" y2=\"" + (H - PAD)
                + "\" stroke=\"#999\"/>\n"
                + "  <line x1=\"" + PAD + "\" y1=\"" + PAD + "\" x2=\"" + PAD + "\" y2=\"" + (H - PAD)
                + "\" stroke=\"#999\"/>\n"
                + String.format(Locale.ROOT, "  <text x=\"%d\" y=\"%d\" font-family=\"sans-serif\" font-size=\"11\""
                + " fill=\"#555\" text-anchor=\"end\">%.0f</text>\n", PAD - 4, PAD + 4, max)
                + String.format(Locale.ROOT, "  <text x=\"%d\" y=\"%d\" font-family=\"sans-serif\" font-size=\"11\""
                + " fill=\"#555\" text-anchor=\"end\">%.0f</text>\n", PAD - 4, H - PAD, min)
                + "  <polyline fill=\"none\" stroke=\"#1f5fbf\" stroke-width=\"2\" points=\"" + points.toString().trim()
                + "\"/>\n"
                + "  <text x=\"" + PAD + "\" y=\"" + (H - 12) + "\" font-family=\"sans-serif\" font-size=\"11\""
                + " fill=\"#555\">" + escape(caption) + "</text>\n"
                + "</svg>\n";
    }

    private static String escape(String s) {
        return s == null ? "" : s.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;")
                .replace("\"", "&quot;");
    }
}
