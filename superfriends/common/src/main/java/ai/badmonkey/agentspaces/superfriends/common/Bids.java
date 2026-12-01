package ai.badmonkey.agentspaces.superfriends.common;

import ai.badmonkey.agentspaces.superfriends.wire.ServiceRequest;
import ai.badmonkey.agentspaces.superfriends.wire.Services;

import java.util.Locale;
import java.util.Map;

/**
 * The price a vendor peer bids for a task on the AUCTION tasks space: the vendor's list price per
 * million input tokens, times the tokens the service is expected to burn, times a fit factor that
 * is 1 for the services the vendor is the home of and 3 for one it merely also offers. The lowest
 * bid takes the entry, so a service two peers offer goes to its home vendor unless that vendor's
 * price is three times the other's. Prices are list prices as of the plan, not billing: an AUCTION
 * bid is a control signal (lying bidders are an accepted risk).
 */
public final class Bids {

    /** Dollars per million input tokens, by vendor peer. */
    public static final Map<String, Double> PRICE_PER_MILLION = Map.of(
            "grok", 3.0, "gpt", 1.25, "claude", 15.0, "search", 0.1);

    /** Expected input tokens per service, for the estimate. */
    public static final Map<String, Integer> TOKENS = Map.ofEntries(
            Map.entry("x-search", 1500), Map.entry("social-sentiment", 2000), Map.entry("buzz", 500),
            Map.entry("filings", 4000), Map.entry("fundamentals", 1000), Map.entry("options-chain", 1000),
            Map.entry("chart", 300), Map.entry("entity-lookup", 3000), Map.entry("document-digest", 6000),
            Map.entry("report", 8000), Map.entry("deck", 3000), Map.entry("web-search", 800));

    public static final double HOME = 1.0;
    public static final double VISITOR = 3.0;

    private Bids() {
    }

    /** The bid of {@code vendor} for a task entry; a huge bid for anything that is not a service request. */
    public static double bid(String vendor, Object entry) {
        if (!(entry instanceof ServiceRequest request)) {
            return Double.MAX_VALUE;
        }
        String service = request.service();
        double price = PRICE_PER_MILLION.getOrDefault(vendor.toLowerCase(Locale.ROOT), 10.0);
        int tokens = TOKENS.getOrDefault(service, 2000);
        double fit = Services.byName(service).map(spec -> spec.peer().equalsIgnoreCase(vendor) ? HOME : VISITOR)
                .orElse(VISITOR);
        return price * tokens / 1_000_000.0 * fit * 1000.0;     // in thousandths of a dollar, for readable logs
    }
}
