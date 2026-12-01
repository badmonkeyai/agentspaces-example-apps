package ai.badmonkey.agentspaces.superfriends.wire;

import java.util.List;
import java.util.Optional;

/**
 * The catalogue of hall services the chair plans with: name, request type, the peer that offers it
 * by default, and the phase it belongs to. GATHER services run before the vote and each ends with a
 * {@link ServiceDone}; REPORT services run after the decision.
 */
public final class Services {

    public enum Phase { GATHER, REPORT }

    /**
     * @param perishable true for a service whose answer goes stale within an hour (the street: posts,
     *                   sentiment, buzz); the chair re-runs these on every inquiry and skips only the
     *                   durable ones when the graph says they are fresh
     */
    public record Spec(String name, Class<?> requestType, String peer, Phase phase, boolean perishable) {
        public Spec(String name, Class<?> requestType, String peer, Phase phase) {
            this(name, requestType, peer, phase, false);
        }

        public ServiceRequest request(String inquiryId, String ticker) {
            return Services.request(name, inquiryId, ticker);
        }
    }

    public static final List<Spec> ALL = List.of(
            new Spec("x-search", XSearchRequest.class, "grok", Phase.GATHER, true),
            new Spec("social-sentiment", SocialSentimentRequest.class, "grok", Phase.GATHER, true),
            new Spec("buzz", BuzzRequest.class, "grok", Phase.GATHER, true),
            new Spec("filings", FilingsRequest.class, "gpt", Phase.GATHER),
            new Spec("fundamentals", FundamentalsRequest.class, "gpt", Phase.GATHER),
            new Spec("options-chain", OptionsChainRequest.class, "gpt", Phase.GATHER),
            new Spec("chart", ChartRequest.class, "gpt", Phase.REPORT),
            new Spec("entity-lookup", EntityLookupRequest.class, "claude", Phase.GATHER),
            new Spec("document-digest", DocumentDigestRequest.class, "claude", Phase.GATHER),
            new Spec("report", ReportRequest.class, "claude", Phase.REPORT),
            new Spec("deck", DeckRequest.class, "claude", Phase.REPORT),
            new Spec("web-search", WebSearchRequest.class, "search", Phase.GATHER));

    public static List<Spec> gather() {
        return ALL.stream().filter(s -> s.phase() == Phase.GATHER).toList();
    }

    /** The gather services the chair never skips. */
    public static List<Spec> perishable() {
        return ALL.stream().filter(Spec::perishable).toList();
    }

    public static List<Spec> report() {
        return ALL.stream().filter(s -> s.phase() == Phase.REPORT).toList();
    }

    public static Optional<Spec> byName(String name) {
        return ALL.stream().filter(s -> s.name().equals(name)).findFirst();
    }

    public static Optional<Spec> byRequestType(String fullyQualifiedClassName) {
        return ALL.stream().filter(s -> s.requestType().getName().equals(fullyQualifiedClassName)).findFirst();
    }

    /** Builds the request for a service with its default arguments. */
    public static ServiceRequest request(String service, String inquiryId, String ticker) {
        return switch (service) {
            case "x-search" -> new XSearchRequest(inquiryId, ticker, "$" + ticker);
            case "social-sentiment" -> new SocialSentimentRequest(inquiryId, ticker);
            case "buzz" -> new BuzzRequest(inquiryId, ticker);
            case "filings" -> new FilingsRequest(inquiryId, ticker, "10-K");
            case "fundamentals" -> new FundamentalsRequest(inquiryId, ticker);
            case "options-chain" -> new OptionsChainRequest(inquiryId, ticker);
            case "chart" -> new ChartRequest(inquiryId, ticker);
            case "entity-lookup" -> new EntityLookupRequest(inquiryId, ticker);
            case "document-digest" -> new DocumentDigestRequest(inquiryId, ticker, "latest-10-K");
            case "report" -> new ReportRequest(inquiryId, ticker);
            case "deck" -> new DeckRequest(inquiryId, ticker);
            case "web-search" -> new WebSearchRequest(inquiryId, ticker, ticker + " company news");
            default -> throw new IllegalArgumentException("unknown service " + service);
        };
    }

    private Services() {
    }
}
