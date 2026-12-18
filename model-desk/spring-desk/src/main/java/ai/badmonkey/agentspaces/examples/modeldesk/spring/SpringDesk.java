/*
 * Copyright 2026 Bad Monkey, Inc.
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *      https://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */

package ai.badmonkey.agentspaces.examples.modeldesk.spring;

import ai.badmonkey.agentspaces.examples.modeldesk.wire.Desk;
import ai.badmonkey.agentspaces.examples.modeldesk.wire.Desk.Ask;
import ai.badmonkey.agentspaces.examples.modeldesk.wire.Desk.IssueRefund;
import ai.badmonkey.agentspaces.examples.modeldesk.wire.Desk.Refund;
import ai.badmonkey.agentspaces.examples.modeldesk.wire.Desk.Reply;
import ai.badmonkey.agentspaces.examples.modeldesk.wire.Desk.Review;
import ai.badmonkey.agentspaces.examples.modeldesk.wire.Desk.ReviewAsk;
import ai.badmonkey.agentspaces.springai.FleetContext;
import ai.badmonkey.agentspaces.springai.agent.FleetAgents;
import ai.badmonkey.agentspaces.springai.agent.FleetRulesFeature;
import ai.badmonkey.agentspaces.springai.guardrail.FleetGuardrails;
import ai.badmonkey.agentspaces.springai.model.ModelServer;
import io.micrometer.observation.ObservationRegistry;
import org.springframework.ai.agent.Agent;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.chat.model.ChatModel;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.boot.SpringBootConfiguration;
import org.springframework.boot.autoconfigure.EnableAutoConfiguration;
import org.springframework.boot.builder.SpringApplicationBuilder;
import org.springframework.context.ConfigurableApplicationContext;
import org.springframework.context.annotation.Bean;

import java.util.Arrays;
import java.util.List;

/**
 * The model desk's Spring JVMs (PLAN.md, "Who does what"). JVM 1 runs desk replica A; JVM 2 runs desk replica B and,
 * as a second Spring Boot application on its own peer, the Spring AI model server with its reviewer. Their configuration
 * is in {@code application.yml}, {@code application-desk.yml} and {@code application-models.yml}.
 *
 * <p>{@code SpringDesk <a|b> <port> <seed port> [--with-models <models port>]}
 */
public final class SpringDesk {

    private SpringDesk() {
    }

    /** A desk replica: the graph, served; the fleet's guardrails and rules on it; the rule gate on its peer. */
    @SpringBootConfiguration
    @EnableAutoConfiguration
    public static class DeskApp {

        @Bean
        Agent<Ask, Reply> deskAgent(@Qualifier("fleetChatModel") ChatModel fleetChatModel, FleetAgents agents,
                                    FleetContext fleet, FleetGuardrails guardrails, ObjectProvider<FleetRulesFeature> rules) {
            // the refund tool's calls are dry-checked against the rules before they cross the fleet (moment 4b)
            rules.ifAvailable(r -> r.tool(Desk.ISSUE_REFUND, IssueRefund.class,
                    i -> new Refund(i.caseId(), i.order(), i.amount(), i.approval())));
            return ModelDesk.desk(fleetChatModel, agents, fleet.group(), guardrails);
        }

        /** The run tree: each served run's steps, for the control line's {@code steps <run>}. */
        @Bean
        RunSteps runSteps() {
            return new RunSteps();
        }
    }

    /** JVM 2's models peer: the Spring AI model server for desk-model and reviewer-a, and the Spring reviewer. */
    @SpringBootConfiguration
    @EnableAutoConfiguration
    public static class ModelsApp {

        @Bean
        ChatModel scriptedModel(ObservationRegistry observations) {
            return new ScriptedChatModel(Desk.DESK_MODEL, observations);
        }

        @Bean
        Agent<ReviewAsk, Review> reviewerAgent(@Qualifier("fleetChatModel") ChatModel fleetChatModel) {
            return new SpringReviewer(ChatClient.builder(fleetChatModel).build());
        }
    }

    /** Starts a Spring Boot peer of the group with one profile's configuration. */
    static ConfigurableApplicationContext start(Class<?> app, String profile, int port, int seedPort) {
        return new SpringApplicationBuilder(app).profiles(profile)
                .properties("modeldesk.port=" + port, "modeldesk.seed=" + seedPort).run();
    }

    public static void main(String[] args) throws InterruptedException {
        String replica = args.length > 0 ? args[0] : "a";
        int port = args.length > 1 ? Integer.parseInt(args[1]) : Desk.DESK_A_PORT;
        int seed = args.length > 2 ? Integer.parseInt(args[2]) : Desk.MODELS_LC4J_PORT;
        int with = Arrays.asList(args).indexOf("--with-models");
        int modelsPort = with >= 0 && with + 1 < args.length ? Integer.parseInt(args[with + 1]) : 0;

        ConfigurableApplicationContext models = null;
        if (modelsPort > 0) {
            models = start(ModelsApp.class, "models", modelsPort, seed);
            System.out.println("{\"ready\":true,\"peer\":\"models-spring\",\"port\":" + modelsPort + ",\"peerId\":\""
                    + models.getBean(FleetContext.class).peerId().value() + "\"}");
        }
        ConfigurableApplicationContext desk = start(DeskApp.class, "desk", port, seed);
        Control.listen(models == null ? null : models.getBean(ModelServer.class), desk, replica);
        System.out.println("{\"ready\":true,\"peer\":\"desk-" + replica + "\",\"port\":" + port + ",\"pid\":"
                + ProcessHandle.current().pid() + "}");

        List<ConfigurableApplicationContext> apps = models == null ? List.of(desk) : List.of(models, desk);
        while (apps.stream().anyMatch(ConfigurableApplicationContext::isActive)) {
            Thread.sleep(1000);
        }
    }
}
