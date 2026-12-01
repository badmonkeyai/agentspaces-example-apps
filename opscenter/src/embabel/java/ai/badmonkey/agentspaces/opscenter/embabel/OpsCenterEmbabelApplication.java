/*
 * Copyright 2026 Bad Monkey, Inc.
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *     http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */
package ai.badmonkey.agentspaces.opscenter.embabel;

import ai.badmonkey.agentspaces.agent.remote.RemoteActions;
import ai.badmonkey.agentspaces.embabel.EmbabelRemoteActions;
import ai.badmonkey.agentspaces.opscenter.OpsCenter;
import ai.badmonkey.agentspaces.opscenter.domain.Incidents.Diagnosis;
import ai.badmonkey.agentspaces.opscenter.domain.Incidents.Incident;
import ai.badmonkey.agentspaces.opscenter.fleet.Bridge;
import ai.badmonkey.agentspaces.opscenter.models.Models;
import com.embabel.agent.api.annotation.AchievesGoal;
import com.embabel.agent.api.annotation.Action;
import com.embabel.agent.api.annotation.Agent;
import com.embabel.agent.config.annotation.EnableAgents;
import com.embabel.agent.core.AgentPlatform;
import com.embabel.agent.core.AgentProcess;
import com.embabel.agent.core.ProcessOptions;
import com.embabel.agent.spi.support.springai.SpringAiLlmService;
import org.springframework.boot.CommandLineRunner;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.builder.SpringApplicationBuilder;
import org.springframework.context.annotation.Bean;

import java.time.Duration;
import java.util.Arrays;
import java.util.List;
import java.util.Map;

/**
 * The operations center with Embabel's planner in the planner seat. Compiled only under
 * {@code -Pembabel}, which puts real Embabel on the classpath.
 *
 * <p>The planner knows two local actions: turn a report into an {@link Incident}, and turn a
 * {@link Diagnosis} into a {@link Briefing}. It cannot get from one to the other on its own.
 * The bridge generates an {@code @Agent} from the fleet's AgentCards with one typed action
 * per card and deploys it beside the local one. {@code AgentPlatform.createAgent} then
 * composes every deployed action into one planning space, and GOAP plans
 * {@code raise -> triage_Incident -> brief}, where the middle step is a leased round trip
 * through the incidents space. Writing that incident also wakes the rest of the center, so
 * the risk panel, the officer and the executors run as usual.
 *
 * <pre>
 * mvn -Pembabel compile exec:java -Dopscenter.main=ai.badmonkey.agentspaces.opscenter.embabel.OpsCenterEmbabelApplication
 * </pre>
 */
@SpringBootApplication
@EnableAgents
public class OpsCenterEmbabelApplication {

    /** What the planner is handed. */
    public record IncidentReport(String incidentId, String source, String summary, String severity) {
    }

    /** The planner's goal. */
    public record Briefing(String incidentId, String cause, double confidence, String diagnosedBy) {
    }

    public static void main(String[] args) {
        // This process is the planner only. The fleet is boarded in code and bridged by hand,
        // so neither the AgentSpaces starter nor its Embabel auto-configuration (which binds
        // @Agent beans through the starter's peer) may stand up a peer of its own here.
        new SpringApplicationBuilder(OpsCenterEmbabelApplication.class)
                .properties(Map.of(
                        "spring.main.web-application-type", "none",
                        "spring.autoconfigure.exclude",
                        "ai.badmonkey.agentspaces.spring.AgentSpacesAutoConfiguration,"
                                + "ai.badmonkey.agentspaces.spring.AgentSpacesConsoleAutoConfiguration,"
                                + "ai.badmonkey.agentspaces.spring.AgentSpacesA2aAutoConfiguration,"
                                + "ai.badmonkey.agentspaces.embabel.EmbabelAgentSpacesAutoConfiguration"))
                // Embabel ships its own default-llm, which outranks builder properties; a
                // command-line argument outranks both.
                .run(withDefaultLlm(args));
    }

    static String[] withDefaultLlm(String[] args) {
        if (Arrays.stream(args).anyMatch(a -> a.startsWith("--embabel.models.default-llm"))) {
            return args;
        }
        String[] extended = Arrays.copyOf(args, args.length + 1);
        extended[args.length] = "--embabel.models.default-llm=opscenter";
        return extended;
    }

    /** Embabel's model, from the same place the agents get theirs: OpenAI with a key, otherwise the script. */
    @Bean
    SpringAiLlmService opsCenterLlm() {
        return new SpringAiLlmService("opscenter", "opscenter", Models.fromEnvironment().model("planner"));
    }

    @Bean
    CommandLineRunner standWatch(AgentPlatform platform) {
        return args -> {
            boolean watch = List.of(args).contains("--watch");
            Models models = Models.fromEnvironment();
            OpsCenter.Seating ops = OpsCenter.board(models, OpsCenter.Options.fromEnvironment().withoutCrash());
            System.out.println("console: http://localhost:" + ops.consolePort() + "/");

            RemoteActions remote = Bridge.remoteActions(ops.planner());
            Bridge.awaitTriage(remote, Duration.ofSeconds(60))
                    .orElseThrow(() -> new IllegalStateException("the triage card did not arrive"));
            System.out.println("fleet actions discovered: " + remote.available().size()
                    + ", including triage (Incident -> Diagnosis)");
            EmbabelRemoteActions bridge = Bridge.bridge(remote);
            if (!bridge.deployTo(platform)) {
                throw new IllegalStateException("the fleet agent did not deploy; are the cards in?");
            }

            // One planning space over the local planner and the generated fleet agent.
            com.embabel.agent.core.Agent planner = platform.createAgent("opscenter-planner", "opscenter",
                    "Briefs incidents with the operations center fleet's specialists");
            AgentProcess process = platform.createAgentProcessFrom(planner, ProcessOptions.DEFAULT,
                    new IncidentReport("INC-7", "auth-gateway", "error rate above 10 percent on token refresh", "high"));
            process.run();
            Briefing briefing = process.last(Briefing.class);
            if (briefing == null) {
                throw new IllegalStateException("the planner did not reach a briefing; last result: "
                        + process.lastResult());
            }
            System.out.println("briefing: " + briefing);

            if (watch) {
                Thread.currentThread().join();
            } else {
                ops.close();
            }
        };
    }

    @Agent(description = "Turns an incident report into a briefing with the operations center fleet")
    public static class OpsPlannerAgent {

        @Action
        public Incident raise(IncidentReport report) {
            return new Incident(report.incidentId(), report.source(), report.summary(), report.severity());
        }

        @AchievesGoal(description = "A briefing on the incident's most likely cause")
        @Action
        public Briefing brief(Diagnosis diagnosis) {
            return new Briefing(diagnosis.incidentId(), diagnosis.cause(), diagnosis.confidence(),
                    diagnosis.diagnosedBy());
        }
    }
}
