package ai.badmonkey.agentspaces.superfriends.planner;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.AutoConfigurationExcludeFilter;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.TypeExcludeFilter;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.ApplicationListener;
import org.springframework.context.ConfigurableApplicationContext;
import org.springframework.context.annotation.ComponentScan;
import org.springframework.context.annotation.FilterType;
import org.springframework.context.event.ContextClosedEvent;

import java.util.concurrent.CountDownLatch;

/**
 * The planner peer: the seed of the superfriends fleet and the chair of its hall. Everything the
 * chair does is a {@code @SpaceAgent} bean in this package; the console commands live under
 * {@code console}; the desk is formed by {@link DeskRunner} after the fleet is up.
 *
 * <p>The component scan is Boot's default plus one exclusion: the {@code embabel} subpackage, which
 * exists only when the module is built with {@code -Pembabel}. Its classes belong to the second main,
 * {@code EmbabelPlannerApp}, which registers them itself; this main must not pick up Embabel's agent
 * or configuration even when the profile's classes sit in {@code target/classes}. For the same reason
 * Embabel's platform auto-configuration (which insists on a model and would fail this peer with "No
 * models detected") and the AgentSpaces Embabel bridge are excluded by name, so the plain planner boots
 * the same whether or not the Embabel jars are on its classpath.
 */
@SpringBootApplication(excludeName = {
        "com.embabel.agent.autoconfigure.platform.AgentPlatformAutoConfiguration",
        "com.embabel.agent.autoconfigure.platform.cache.AgentCacheProviderAutoConfiguration",
        "com.embabel.agent.autoconfigure.platform.cache.CacheSnapshotStoreAutoConfiguration",
        "ai.badmonkey.agentspaces.embabel.EmbabelAgentSpacesAutoConfiguration"})
@ComponentScan(excludeFilters = {
        @ComponentScan.Filter(type = FilterType.CUSTOM, classes = TypeExcludeFilter.class),
        @ComponentScan.Filter(type = FilterType.CUSTOM, classes = AutoConfigurationExcludeFilter.class),
        @ComponentScan.Filter(type = FilterType.REGEX, pattern = PlannerApp.EMBABEL_PACKAGE_PATTERN)})
@EnableConfigurationProperties(PlannerProperties.class)
public class PlannerApp {

    /** The Embabel seat's package, left to {@code EmbabelPlannerApp}. */
    static final String EMBABEL_PACKAGE_PATTERN = "ai\\.badmonkey\\.agentspaces\\.superfriends\\.planner\\.embabel\\..*";

    public static void main(String[] args) throws InterruptedException {
        // A non-web Boot application returns from main once the context is up, and the fleet's threads
        // are daemons, so the JVM would exit at once; block until the context closes (Ctrl-C, SIGTERM).
        ConfigurableApplicationContext context = SpringApplication.run(PlannerApp.class, args);
        CountDownLatch closed = new CountDownLatch(1);
        context.addApplicationListener((ApplicationListener<ContextClosedEvent>) event -> closed.countDown());
        closed.await();
    }
}
