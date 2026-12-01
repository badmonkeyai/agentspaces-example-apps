package ai.badmonkey.agentspaces.superfriends.search;

import ai.badmonkey.agentspaces.runtime.FleetRuntime;
import ai.badmonkey.agentspaces.runtime.PropertiesLoader;
import ai.badmonkey.agentspaces.spring.AgentSpacesProperties;
import ai.badmonkey.agentspaces.superfriends.wire.Hall;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/**
 * The search peer: a {@link FleetRuntime} from the classpath {@code search.yaml} with the
 * {@code web-search} service bound. Bind and seeds come from {@code SUPERFRIENDS_BIND} and
 * {@code SUPERFRIENDS_SEEDS}, read as a system property first and the environment second, so the
 * fleet test and a demo can run side by side (CONTRACT.md section 2).
 */
public final class SearchPeer implements AutoCloseable {

    public static final String RESOURCE = "search.yaml";
    public static final String BIND = "SUPERFRIENDS_BIND";
    public static final String SEEDS = "SUPERFRIENDS_SEEDS";
    public static final String MCP_URL = "SUPERFRIENDS_SEARCH_MCP_URL";
    public static final String MCP_TOOL = "SUPERFRIENDS_SEARCH_MCP_TOOL";

    private static final Logger LOG = LoggerFactory.getLogger(SearchPeer.class);

    private final FleetRuntime runtime;
    private final Searcher searcher;

    private SearchPeer(FleetRuntime runtime, Searcher searcher) {
        this.runtime = runtime;
        this.searcher = searcher;
    }

    /** Bind and seeds from the settings, the searcher from {@code SUPERFRIENDS_SEARCH_MCP_URL}. */
    public static SearchPeer start() {
        return start(setting(BIND, null), setting(SEEDS, null), Searcher.fromEnvironment());
    }

    /**
     * Starts the runtime and binds the service.
     *
     * @param bind     host:port to listen on, or null for the YAML default
     * @param seeds    comma-separated host:port list, or null for the YAML default
     * @param searcher where the results come from
     */
    public static SearchPeer start(String bind, String seeds, Searcher searcher) {
        Objects.requireNonNull(searcher, "searcher");
        FleetRuntime runtime = FleetRuntime.start(properties(bind, seeds));
        try {
            runtime.bind(new WebSearch(runtime.context(Hall.GROUP).group().space(Hall.KNOWLEDGE), searcher));
        } catch (RuntimeException e) {
            runtime.close();
            throw e;
        }
        LOG.info("search peer up on {} seeded from {} ({})", runtime.properties().getBind(),
                runtime.properties().getGroups().get(0).getSeeds(), searcher.getClass().getSimpleName());
        return new SearchPeer(runtime, searcher);
    }

    /** The YAML's {@code agentspaces} subtree with bind and seeds overridden when given. */
    @SuppressWarnings("unchecked")
    public static AgentSpacesProperties properties(String bind, String seeds) {
        Map<String, Object> agentspaces;
        try (InputStream in = SearchPeer.class.getResourceAsStream("/" + RESOURCE)) {
            if (in == null) {
                throw new IllegalStateException("no classpath resource " + RESOURCE);
            }
            agentspaces = new LinkedHashMap<>(PropertiesLoader.agentspacesSubtree(PropertiesLoader.tree(in)));
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
        if (bind != null && !bind.isBlank()) {
            agentspaces.put("bind", bind.strip());
        }
        if (seeds != null) {
            List<Object> groups = new ArrayList<>((List<Object>) agentspaces.get("groups"));
            Map<String, Object> group = new LinkedHashMap<>((Map<String, Object>) groups.get(0));
            group.put("seeds", seedList(seeds));
            groups.set(0, group);
            agentspaces.put("groups", groups);
        }
        return PropertiesLoader.map(agentspaces);
    }

    /** A system property first, the environment second, then the fallback. */
    public static String setting(String name, String fallback) {
        String value = System.getProperty(name);
        if (value == null || value.isBlank()) {
            value = System.getenv(name);
        }
        return value == null || value.isBlank() ? fallback : value.strip();
    }

    static List<String> seedList(String seeds) {
        return Arrays.stream(seeds.split(",")).map(String::strip).filter(s -> !s.isEmpty()).toList();
    }

    public FleetRuntime runtime() {
        return runtime;
    }

    @Override
    public void close() {
        try {
            runtime.close();
        } finally {
            if (searcher instanceof AutoCloseable closeable) {
                try {
                    closeable.close();
                } catch (Exception e) {
                    LOG.debug("closing the searcher failed", e);
                }
            }
        }
    }
}
