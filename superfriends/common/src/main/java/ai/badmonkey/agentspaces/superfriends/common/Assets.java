package ai.badmonkey.agentspaces.superfriends.common;

import ai.badmonkey.agentspaces.api.ad.AssetCard;
import ai.badmonkey.agentspaces.api.space.Space;
import ai.badmonkey.agentspaces.connect.DataQueryClient;
import ai.badmonkey.agentspaces.discovery.DiscoveryService;
import ai.badmonkey.agentspaces.superfriends.wire.Hall;

import java.time.Duration;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;

/**
 * The two knowledge assets as seen by any peer: the graph (named queries) and the vector store
 * (a search). Each query first checks that a card for the asset is visible, so a peer on a fleet
 * without the asset gets an empty answer at once instead of waiting out the data-query timeout.
 */
public final class Assets {

    public static final Duration DEFAULT_TIMEOUT = Duration.ofSeconds(8);

    private final DataQueryClient client;
    private final DiscoveryService discovery;
    private final Duration timeout;

    public Assets(Space dataSpace, DiscoveryService discovery, String requester) {
        this(dataSpace, discovery, requester, DEFAULT_TIMEOUT);
    }

    public Assets(Space dataSpace, DiscoveryService discovery, String requester, Duration timeout) {
        this.client = new DataQueryClient(Objects.requireNonNull(dataSpace, "dataSpace"), requester);
        this.discovery = Objects.requireNonNull(discovery, "discovery");
        this.timeout = Objects.requireNonNull(timeout, "timeout");
    }

    public boolean available(String asset) {
        return !discovery.find(AssetCard.class, c -> asset.equals(c.asset())).isEmpty();
    }

    /** Runs a query against an asset; empty rows when the asset is absent, times out, or errors. */
    public List<Map<String, String>> query(String asset, Map<String, String> parameters) {
        if (!available(asset)) {
            return List.of();
        }
        Optional<DataQueryClient.Fetched> fetched = client.fetch(asset, parameters, timeout);
        if (fetched.isEmpty() || fetched.get().result().error() != null) {
            return List.of();
        }
        return fetched.get().result().rows();
    }

    // The graph's named queries (CONTRACT.md §6).

    public List<Map<String, String>> facts(String kind, String name) {
        return query(Hall.ASSET_GRAPH, params("q", "facts", "kind", kind, "name", name));
    }

    public List<Map<String, String>> neighbors(String kind, String name, int depth) {
        return query(Hall.ASSET_GRAPH, params("q", "neighbors", "kind", kind, "name", name, "depth",
                Integer.toString(depth)));
    }

    public List<Map<String, String>> timeline(String ticker) {
        return query(Hall.ASSET_GRAPH, params("q", "timeline", "ticker", ticker));
    }

    public List<Map<String, String>> coverage(String ticker) {
        return query(Hall.ASSET_GRAPH, params("q", "coverage", "ticker", ticker));
    }

    public List<Map<String, String>> contradictions(String ticker) {
        return query(Hall.ASSET_GRAPH, params("q", "contradictions", "ticker", ticker));
    }

    public List<Map<String, String>> path(String from, String to) {
        return query(Hall.ASSET_GRAPH, params("q", "path", "from", from, "to", to));
    }

    // The vector store (Spring AI's VectorStoreAssetProvider parameters).

    public List<Map<String, String>> search(String text, int topK) {
        return query(Hall.ASSET_VECTORS, params("query", text, "topK", Integer.toString(topK)));
    }

    /** A search restricted by a Spring AI filter expression over the documents' metadata, such as {@code ticker == 'ACME'}. */
    public List<Map<String, String>> search(String text, int topK, String filter) {
        if (filter == null || filter.isBlank()) {
            return search(text, topK);
        }
        return query(Hall.ASSET_VECTORS, params("query", text, "topK", Integer.toString(topK), "filter", filter));
    }

    /** The filter expression that keeps a search to the passages indexed under {@code ticker}. */
    public static String tickerFilter(String ticker) {
        if (ticker == null || ticker.isBlank()) {
            return null;
        }
        return "ticker == '" + ticker + "'";
    }

    public DataQueryClient client() {
        return client;
    }

    static Map<String, String> params(String... kv) {
        Map<String, String> m = new LinkedHashMap<>();
        for (int i = 0; i + 1 < kv.length; i += 2) {
            m.put(kv[i], kv[i + 1]);
        }
        return m;
    }
}
