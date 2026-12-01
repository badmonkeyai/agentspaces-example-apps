package ai.badmonkey.agentspaces.superfriends.grok;

import ai.badmonkey.agentspaces.langchain4j.LangChain4jSettings;
import ai.badmonkey.agentspaces.runtime.PropertiesLoader;
import ai.badmonkey.agentspaces.spring.AgentSpacesProperties;
import ai.badmonkey.agentspaces.superfriends.wire.Hall;

import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * The peer's configuration: the classpath {@code grok.yaml} with {@code SUPERFRIENDS_BIND} and
 * {@code SUPERFRIENDS_SEEDS} (a system property first, then the environment) written over
 * {@code agentspaces.bind} and {@code agentspaces.groups[0].seeds} before anything is bound.
 */
public final class GrokConfig {

    public static final String RESOURCE = "grok.yaml";
    public static final String BIND = "SUPERFRIENDS_BIND";
    public static final String SEEDS = "SUPERFRIENDS_SEEDS";

    private final Map<String, Object> agentspaces;

    private GrokConfig(Map<String, Object> agentspaces) {
        this.agentspaces = agentspaces;
    }

    /** {@code grok.yaml} with the environment's overrides applied. */
    public static GrokConfig load() {
        return load(RESOURCE);
    }

    public static GrokConfig load(String resource) {
        Map<String, Object> document;
        try (InputStream in = GrokConfig.class.getResourceAsStream("/" + resource)) {
            if (in == null) {
                throw new IllegalArgumentException("no classpath resource " + resource);
            }
            document = PropertiesLoader.tree(in);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
        Map<String, Object> agentspaces = mutable(PropertiesLoader.agentspacesSubtree(document));
        setting(BIND).ifPresent(bind -> agentspaces.put("bind", bind));
        setting(SEEDS).ifPresent(seeds -> group(agentspaces).put("seeds", split(seeds)));
        return new GrokConfig(agentspaces);
    }

    /** The {@code agentspaces} subtree bound to the starter's properties (the runtime's input). */
    public AgentSpacesProperties properties() {
        return PropertiesLoader.map(agentspaces);
    }

    /** The {@code agentspaces.langchain4j} subtree (the facade's input). */
    @SuppressWarnings("unchecked")
    public LangChain4jSettings langchain4j() {
        return LangChain4jSettings.from((Map<String, Object>) agentspaces.getOrDefault("langchain4j", Map.of()));
    }

    /** The model this peer serves, from {@code model-server.models}; {@link Hall#MODEL_GROK} when none is listed. */
    public String servedModel() {
        List<String> models = langchain4j().modelServer().models();
        return models.isEmpty() ? Hall.MODEL_GROK : models.get(0);
    }

    public String bind() {
        return String.valueOf(agentspaces.get("bind"));
    }

    @SuppressWarnings("unchecked")
    public List<String> seeds() {
        Object seeds = group(agentspaces).get("seeds");
        return seeds instanceof List<?> list ? (List<String>) list : List.of();
    }

    public String groupName() {
        return String.valueOf(group(agentspaces).get("name"));
    }

    /** A system property, else an environment variable, of the given name; blank counts as absent. */
    static Optional<String> setting(String name) {
        String value = System.getProperty(name);
        if (value == null || value.isBlank()) {
            value = System.getenv(name);
        }
        return value == null || value.isBlank() ? Optional.empty() : Optional.of(value.trim());
    }

    static List<String> split(String csv) {
        return Arrays.stream(csv.split(",")).map(String::trim).filter(s -> !s.isEmpty()).toList();
    }

    @SuppressWarnings("unchecked")
    private static Map<String, Object> group(Map<String, Object> agentspaces) {
        Object groups = agentspaces.get("groups");
        if (!(groups instanceof List<?> list) || list.isEmpty() || !(list.get(0) instanceof Map<?, ?>)) {
            throw new IllegalStateException("grok.yaml declares no agentspaces.groups[0]");
        }
        return (Map<String, Object>) list.get(0);
    }

    /** A deep mutable copy, so the overrides never touch the parsed document's own collections. */
    @SuppressWarnings("unchecked")
    private static Map<String, Object> mutable(Map<String, Object> tree) {
        return (Map<String, Object>) copy(tree);
    }

    private static Object copy(Object value) {
        if (value instanceof Map<?, ?> map) {
            Map<String, Object> out = new LinkedHashMap<>();
            map.forEach((k, v) -> out.put(String.valueOf(k), copy(v)));
            return out;
        }
        if (value instanceof List<?> list) {
            List<Object> out = new ArrayList<>(list.size());
            list.forEach(item -> out.add(copy(item)));
            return out;
        }
        return value;
    }
}
