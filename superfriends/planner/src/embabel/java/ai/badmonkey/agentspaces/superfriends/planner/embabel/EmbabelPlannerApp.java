package ai.badmonkey.agentspaces.superfriends.planner.embabel;

import ai.badmonkey.agentspaces.agent.AgentSpaces;
import ai.badmonkey.agentspaces.embabel.EmbabelRemoteActions;
import ai.badmonkey.agentspaces.identity.PeerIdentity;
import ai.badmonkey.agentspaces.superfriends.planner.PlannerApp;
import ai.badmonkey.agentspaces.superfriends.planner.PlannerProperties;
import ai.badmonkey.agentspaces.superfriends.planner.Planning;
import ai.badmonkey.agentspaces.superfriends.planner.embabel.HallPlanner.Question;
import ai.badmonkey.agentspaces.superfriends.planner.embabel.HallPlanner.Verdict;
import com.embabel.agent.config.annotation.EnableAgents;
import com.embabel.agent.core.AgentPlatform;
import com.embabel.agent.spi.support.springai.SpringAiLlmService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.ai.chat.model.ChatModel;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.boot.autoconfigure.AutoConfigurationExcludeFilter;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.builder.SpringApplicationBuilder;
import org.springframework.boot.context.TypeExcludeFilter;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.ApplicationListener;
import org.springframework.context.ConfigurableApplicationContext;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.ComponentScan;
import org.springframework.context.annotation.FilterType;
import org.springframework.context.annotation.Primary;
import org.springframework.context.event.ContextClosedEvent;

import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CountDownLatch;

/**
 * The planner peer with Embabel's GOAP planner in the chair's seat (PLAN.md section 8). Compiled only
 * under {@code -Pembabel}. It is the same peer as {@link PlannerApp} (the same application.yaml,
 * starter, console, chair, join, motion, decision desk and desk), plus:
 *
 * <ul>
 *   <li>Embabel's platform ({@code @EnableAgents}) with a {@link SpringAiLlmService} named
 *       {@code superfriends} over the planner's own {@code ChatModel} (scripted at level 0), made the
 *       default LLM by command-line argument, since Embabel's own default outranks builder properties;</li>
 *   <li>the bridge, built by {@link HallBridge} with the hall's routes (requests into {@code tasks},
 *       results from {@code knowledge} or {@code reports}) and deployed by the starter's auto-deployer
 *       as the generated agent {@code remoteFleet}, redeployed as cards arrive;</li>
 *   <li>the local {@link HallPlanner} agent, whose typed actions GOAP chains through the fleet's
 *       report action: {@code open -> awaitDecision -> commission -> report_ReportRequest -> brief};</li>
 *   <li>{@code superfriends.chair.report-phase=false} by default, so the decision desk leaves the
 *       dossier to the plan.</li>
 * </ul>
 *
 * <pre>
 * mvn -Pembabel package
 * java -cp target/classes:$(cat target/classpath.txt) \
 *     ai.badmonkey.agentspaces.superfriends.planner.embabel.EmbabelPlannerApp --question "Should we hold into earnings?" --ticker ACME
 * </pre>
 *
 * Without {@code --question} the seat boots, deploys the fleet agent and waits (the console and the
 * hand-written chair work as usual); with it the seat plans and runs the question once the report
 * card is in, prints the verdict and keeps running.
 */
@SpringBootApplication
@ComponentScan(basePackageClasses = PlannerApp.class, excludeFilters = {
        @ComponentScan.Filter(type = FilterType.CUSTOM, classes = TypeExcludeFilter.class),
        @ComponentScan.Filter(type = FilterType.CUSTOM, classes = AutoConfigurationExcludeFilter.class),
        @ComponentScan.Filter(type = FilterType.ASSIGNABLE_TYPE, classes = PlannerApp.class)})
@EnableConfigurationProperties({PlannerProperties.class, EmbabelProperties.class})
@EnableAgents
public class EmbabelPlannerApp {

    private static final Logger LOG = LoggerFactory.getLogger(EmbabelPlannerApp.class);
    public static final String LLM = "superfriends";

    public static void main(String[] args) throws InterruptedException {
        ConfigurableApplicationContext context = run(args);
        CountDownLatch closed = new CountDownLatch(1);
        context.addApplicationListener((ApplicationListener<ContextClosedEvent>) event -> closed.countDown());
        closed.await();
    }

    /**
     * Boots the seat: the planner's defaults plus the report-phase toggle (below application.yaml and
     * any {@code --key=value} argument) and Embabel's default LLM as an argument.
     */
    public static ConfigurableApplicationContext run(String... args) {
        return new SpringApplicationBuilder(EmbabelPlannerApp.class)
                .properties(Map.of("superfriends.chair.report-phase", "false"))
                .run(withDefaultLlm(args));
    }

    static String[] withDefaultLlm(String[] args) {
        if (Arrays.stream(args).anyMatch(a -> a.startsWith("--embabel.models.default-llm"))) {
            return args;
        }
        String[] extended = Arrays.copyOf(args, args.length + 1);
        extended[args.length] = "--embabel.models.default-llm=" + LLM;
        return extended;
    }

    /** Embabel's model: the planner's own ChatModel (the fleet's is a fallback), scripted without a key. */
    @Bean
    SpringAiLlmService superfriendsLlm(ChatModel plannerChatModel) {
        return new SpringAiLlmService(LLM, "superfriends", plannerChatModel);
    }

    /** The bridge with the hall's routes; the starter's auto-configuration backs off to it and deploys it. */
    @Bean
    EmbabelRemoteActions embabelRemoteActions(AgentSpaces.GroupContext group, PeerIdentity identity,
                                              EmbabelProperties settings) {
        return HallBridge.bridge(HallBridge.remoteActions(group, identity.peerId()), settings.actionTimeout());
    }

    /** Collected by Embabel's platform: logs each GOAP plan as it is formulated. */
    @Bean
    PlanLog planLog() {
        return new PlanLog();
    }

    @Bean
    HallSeat hallSeat(AgentPlatform platform, EmbabelRemoteActions bridge, EmbabelProperties settings, PlanLog plans) {
        return new HallSeat(platform, bridge, settings, plans);
    }

    /** The chair's planning seam: the recall rule, plus a log line of the platform's action set per inquiry. */
    @Bean
    @Primary
    Planning embabelPlanning(ObjectProvider<AgentPlatform> platform) {
        return new EmbabelPlanning(platform);
    }

    /** {@code --question "..." --ticker T}: plan and run one question once the fleet's report card is in. */
    @Bean
    ApplicationRunner askTheHall(HallSeat seat) {
        return args -> {
            String question = first(args, "question");
            if (question == null) {
                LOG.info("Embabel seat up; no --question given, waiting for inquiries from the console or the fleet");
                return;
            }
            String ticker = first(args, "ticker");
            if (ticker == null || ticker.isBlank()) {
                ticker = "ACME";
            }
            if (!seat.awaitFleet()) {
                LOG.warn("the report card is not on the fleet yet; planning anyway, the report step may time out");
            }
            Verdict verdict = seat.ask(new Question(ticker, question));
            LOG.info("verdict: {}", verdict);
            System.out.println("verdict on " + verdict.ticker() + " (" + verdict.inquiryId() + "): " + verdict.position()
                    + "\n" + verdict.summary());
        };
    }

    private static String first(ApplicationArguments args, String name) {
        List<String> values = args.getOptionValues(name);
        return values == null || values.isEmpty() ? null : values.get(0);
    }
}
