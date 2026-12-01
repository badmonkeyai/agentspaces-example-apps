package ai.badmonkey.agentspaces.superfriends.common;

import java.util.List;
import java.util.Map;

/**
 * The canned facts about one fictional ticker, read from {@code fixtures/<TICKER>.json}. Level 0 runs
 * the whole hall from these; a live run replaces each piece with the vendor's API or an MCP server.
 */
public record Fixture(String ticker, String company, String sector, String hq, String ceo, String cfo,
                      String nextEarnings, List<Person> people, List<RelationRow> relations, List<Post> posts,
                      Buzz buzz, List<Filing> filings, Fundamentals fundamentals, Options options,
                      List<Double> prices, List<News> news, List<Web> web, int riskFactors,
                      List<String> riskNotes) {

    public record Person(String name, String role, String note) {
    }

    /** {@code kind:name} on both ends. */
    public record RelationRow(String subject, String predicate, String object) {
    }

    public record Post(String author, String text, double sentiment, String url) {
    }

    public record Buzz(int mentions24h, int mentionsPrior24h, double velocity) {
    }

    public record Filing(String form, String section, String excerpt, String url) {
    }

    public record Fundamentals(double pe, double revenueGrowth, double grossMargin, double debtToEquity,
                               double cashMillions, double revenueMillions) {
    }

    public record Options(double impliedVolatility, double putCallRatio, String unusual, double nearStrike) {
    }

    public record News(String title, String url, String summary) {
    }

    public record Web(String title, String url, String snippet) {
    }

    public double averagePostSentiment() {
        return posts.stream().mapToDouble(Post::sentiment).average().orElse(0);
    }

    public double lastPrice() {
        return prices.isEmpty() ? 0 : prices.get(prices.size() - 1);
    }

    public Map<String, String> companyFacts() {
        return Map.of("sector", sector, "hq", hq, "ceo", ceo, "cfo", cfo, "nextEarnings", nextEarnings,
                "ticker", ticker);
    }
}
