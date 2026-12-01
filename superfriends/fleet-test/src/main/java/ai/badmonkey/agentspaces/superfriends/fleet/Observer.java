package ai.badmonkey.agentspaces.superfriends.fleet;

import ai.badmonkey.agentspaces.agent.AgentSpaces;
import ai.badmonkey.agentspaces.api.space.Space;
import ai.badmonkey.agentspaces.content.Content;
import ai.badmonkey.agentspaces.langchain4j.LangChain4jFleet;
import ai.badmonkey.agentspaces.langchain4j.LangChain4jSettings;
import ai.badmonkey.agentspaces.runtime.FleetRuntime;
import ai.badmonkey.agentspaces.runtime.PropertiesLoader;
import ai.badmonkey.agentspaces.superfriends.common.Assets;
import ai.badmonkey.agentspaces.superfriends.common.Swarm;
import ai.badmonkey.agentspaces.superfriends.wire.Hall;

import java.io.IOException;
import java.net.ServerSocket;
import java.time.Duration;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * A plain-Java member of the superfriends group with no agents: the test and the demo's inquirer use
 * it to write inquiries, read every space, query the assets, call the fleet's models and fetch the
 * hall's files from the content swarm (a memory store; the traffic audits leave the swarm off).
 */
public final class Observer implements AutoCloseable {

    private final FleetRuntime runtime;
    private final LangChain4jFleet fleet;
    private final String bindHost;
    private final int port;

    private Observer(FleetRuntime runtime, LangChain4jFleet fleet, String bindHost, int port) {
        this.runtime = runtime;
        this.fleet = fleet;
        this.bindHost = bindHost;
        this.port = port;
    }

    /** Founds the group on a free port (the observer is the seed) or joins the given seeds, with the swarm on. */
    public static Observer start(List<String> seeds) {
        return start(seeds, Hall.SPACES, "127.0.0.1", freePort(), true);
    }

    /** The same, with a chosen space list (the traffic audit measures the per-space cost). */
    public static Observer start(List<String> seeds, List<String> spaceNames) {
        return start(seeds, spaceNames, "127.0.0.1", freePort());
    }

    /** An observer bound to a given host and port, for a fleet spread across hosts (HostAudit). */
    public static Observer start(List<String> seeds, List<String> spaceNames, String bindHost, int port) {
        return start(seeds, spaceNames, bindHost, port, false);
    }

    private static Observer start(List<String> seeds, List<String> spaceNames, String bindHost, int port,
                                  boolean swarm) {
        Map<String, Object> group = new LinkedHashMap<>();
        group.put("name", Hall.GROUP);
        group.put("founding", Hall.FOUNDING);
        if (!seeds.isEmpty()) {
            group.put("seeds", new ArrayList<>(seeds));
        }
        List<Map<String, Object>> spaces = new ArrayList<>();
        for (String name : spaceNames) {
            Map<String, Object> space = new LinkedHashMap<>(Map.of("name", name, "settle-window-millis", 200));
            if (Hall.TASKS.equals(name)) {
                space.put("strategy", "AUCTION");       // the services bid for tasks (CONTRACT.md section 5)
                space.put("settle-window-millis", 1000); // every bidder's claim must arrive within the window
            }
            spaces.add(space);
        }
        group.put("spaces", spaces);
        Map<String, Object> agentspaces = new LinkedHashMap<>();
        agentspaces.put("bind", bindHost + ":" + port);
        agentspaces.put("tick-millis", 250);
        agentspaces.put("groups", List.of(group));
        agentspaces.put("security", Map.of("profile", "dev-local"));
        if (swarm) {
            agentspaces.put("content", Map.of("enabled", true, "piece-size", Hall.SWARM_PIECE_SIZE,
                    "store", Map.of("backends", List.of("memory"))));
        }
        FleetRuntime runtime = FleetRuntime.start(PropertiesLoader.map(agentspaces));
        LangChain4jFleet fleet = LangChain4jFleet.builder(runtime)
                .settings(LangChain4jSettings.defaults())
                .modelClient(new LangChain4jSettings.ModelClient(true, Hall.MODEL_REQUESTS, "",
                        Duration.ofSeconds(60), LangChain4jSettings.RestartMode.FAIL))
                .build();
        return new Observer(runtime, fleet, bindHost, port);
    }

    public FleetRuntime runtime() {
        return runtime;
    }

    public LangChain4jFleet fleet() {
        return fleet;
    }

    public AgentSpaces.GroupContext group() {
        return runtime.context().group();
    }

    public Space space(String name) {
        return group().space(name);
    }

    /** The content swarm, when this observer started with it. */
    public Optional<Content> swarm() {
        return Swarm.of(group());
    }

    public Assets assets() {
        return new Assets(space(Hall.DATA), group().discovery(), "observer");
    }

    public int port() {
        return port;
    }

    public String endpoint() {
        return bindHost + ":" + port;
    }

    @Override
    public void close() {
        runtime.close();
    }

    public static int freePort() {
        try (ServerSocket socket = new ServerSocket(0)) {
            return socket.getLocalPort();
        } catch (IOException e) {
            throw new java.io.UncheckedIOException(e);
        }
    }
}
