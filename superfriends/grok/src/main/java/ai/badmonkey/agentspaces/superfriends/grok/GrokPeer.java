package ai.badmonkey.agentspaces.superfriends.grok;

import ai.badmonkey.agentspaces.agent.AgentBinder;
import ai.badmonkey.agentspaces.agent.AgentSpaces;
import ai.badmonkey.agentspaces.langchain4j.LangChain4jFleet;
import ai.badmonkey.agentspaces.langchain4j.model.ModelCatalog;
import ai.badmonkey.agentspaces.runtime.FleetRuntime;
import ai.badmonkey.agentspaces.superfriends.common.Assets;
import ai.badmonkey.agentspaces.superfriends.wire.Hall;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.ArrayList;
import java.util.List;

/**
 * The grok peer, started in-process: a {@link FleetRuntime} from {@link GrokConfig}, a
 * {@link LangChain4jFleet} over it, the three services and the ballot agent bound, and the
 * provider model served to the fleet under its configured name. {@link #close()} unbinds and
 * stops it all; {@link GrokApp} runs one until the JVM ends, the module test runs one beside an
 * observer.
 */
public final class GrokPeer implements AutoCloseable {

    private static final Logger LOG = LoggerFactory.getLogger(GrokPeer.class);
    /** The requester name the asset queries carry. */
    static final String PEER = "grok";

    private final GrokConfig config;
    private final FleetRuntime runtime;
    private final LangChain4jFleet fleet;
    private final Models.Provider provider;
    private final List<AgentBinder.Bound> bound;

    private GrokPeer(GrokConfig config, FleetRuntime runtime, LangChain4jFleet fleet, Models.Provider provider,
                     List<AgentBinder.Bound> bound) {
        this.config = config;
        this.runtime = runtime;
        this.fleet = fleet;
        this.provider = provider;
        this.bound = bound;
    }

    public static GrokPeer start() {
        return start(GrokConfig.load());
    }

    public static GrokPeer start(GrokConfig config) {
        FleetRuntime runtime = FleetRuntime.start(config.properties());
        try {
            LangChain4jFleet fleet = LangChain4jFleet.builder(runtime).settings(config.langchain4j()).build();
            String modelName = config.servedModel();
            Models.Provider provider = Models.provider(fleet, modelName);

            AgentSpaces.GroupContext group = runtime.context().group();
            Assets assets = new Assets(group.space(Hall.DATA), group.discovery(), PEER);
            Street street = new Street(provider.chat(), assets);

            List<AgentBinder.Bound> bound = new ArrayList<>();
            bound.addAll(runtime.bind(new XSearch(street, LiveSearch.fromEnvironment(provider.name()))));
            bound.addAll(runtime.bind(new SocialSentiment(street)));
            bound.addAll(runtime.bind(new Buzz(street)));
            bound.addAll(runtime.bind(new AnalystGrok(street)));

            fleet.modelServer(ModelCatalog.of(modelName, provider.chat(), provider.streaming()));
            LOG.info("grok peer on {} seeding from {}: {} services, {} bound, serving {} ({})", config.bind(),
                    config.seeds(), 3, Hall.ANALYST_GROK, modelName, provider.live() ? "xAI" : "scripted");
            return new GrokPeer(config, runtime, fleet, provider, bound);
        } catch (RuntimeException e) {
            runtime.close();
            throw e;
        }
    }

    public GrokConfig config() {
        return config;
    }

    public FleetRuntime runtime() {
        return runtime;
    }

    public LangChain4jFleet fleet() {
        return fleet;
    }

    public String servedModel() {
        return provider.name();
    }

    /** Whether the provider model is xAI (a key was set) rather than the scripted one. */
    public boolean live() {
        return provider.live();
    }

    @Override
    public void close() {
        for (AgentBinder.Bound handle : bound) {
            try {
                handle.close();
            } catch (RuntimeException e) {
                LOG.warn("unbind failed", e);
            }
        }
        runtime.close();
    }
}
