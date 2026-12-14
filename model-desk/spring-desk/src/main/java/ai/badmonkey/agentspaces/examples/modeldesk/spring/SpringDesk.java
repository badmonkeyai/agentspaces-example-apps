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
import ai.badmonkey.agentspaces.springai.model.ModelServer;
import ai.badmonkey.agentspaces.springai.agent.FleetAgentServer;
import ai.badmonkey.agentspaces.spring.ConstraintGates;
import ai.badmonkey.agentspaces.springai.agent.FleetRulesFeature;
import ai.badmonkey.agentspaces.springai.guardrail.FleetGuardrails;
import org.springframework.ai.agent.Agent;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.chat.model.ChatModel;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.boot.SpringBootConfiguration;
import org.springframework.boot.autoconfigure.EnableAutoConfiguration;
import org.springframework.boot.builder.SpringApplicationBuilder;
import org.springframework.context.ConfigurableApplicationContext;
import org.springframework.context.annotation.Bean;

import java.time.Duration;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * The model desk's Spring JVMs (PLAN.md, "Who does what"). JVM 1 runs desk replica A; JVM 2 runs desk replica B and,
 * as a second Spring application on its own peer, the Spring AI model server with its reviewer.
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
                                    FleetContext fleet, FleetGuardrails guardrails,
                                    org.springframework.beans.factory.ObjectProvider<FleetRulesFeature> rules) {
            // the refund tool's calls are dry-checked against the rules before they cross the fleet (moment 4b); with
            // agentspaces.springai.rules.tool-check off there is no feature, and the tools peer's gate judges alone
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
        ChatModel scriptedModel(io.micrometer.observation.ObservationRegistry observations) {
            return new ScriptedChatModel(Desk.DESK_MODEL, observations);
        }

        @Bean
        Agent<ReviewAsk, Review> reviewerAgent(@Qualifier("fleetChatModel") ChatModel fleetChatModel) {
            return new SpringReviewer(ChatClient.builder(fleetChatModel).build());
        }
    }

    /** The properties every peer of the group shares. */
    static Map<String, Object> group(int port, int seedPort) {
        Map<String, Object> p = new HashMap<>();
        p.put("spring.main.web-application-type", "none");
        p.put("spring.main.banner-mode", "off");
        p.put("agentspaces.security.profile", "dev-local");
        p.put("agentspaces.bind", "127.0.0.1:" + port);
        p.put("agentspaces.groups[0].name", Desk.GROUP);
        p.put("agentspaces.groups[0].founding", Desk.FOUNDING);
        if (seedPort > 0) {
            p.put("agentspaces.groups[0].seeds[0]", "127.0.0.1:" + seedPort);
        }
        for (int i = 0; i < Desk.SPACES.size(); i++) {
            p.put("agentspaces.groups[0].spaces[" + i + "].name", Desk.SPACES.get(i));
        }
        p.put("agentspaces.springai.model-client.enabled", "true");
        p.put("agentspaces.springai.agent.checkpoint.allow-plaintext", "true");
        // one ModelUsage entry per model call, attributed to the run: the "charged once" proof (moment 1)
        p.put("agentspaces.springai.usage.enabled", "true");
        p.put("agentspaces.springai.usage.metrics-space", Desk.USAGE);
        return p;
    }

    /** A desk replica's properties. */
    public static Map<String, Object> deskProperties(int port, int seedPort) {
        Map<String, Object> p = group(port, seedPort);
        p.put("agentspaces.springai.model-client.model", Desk.DESK_MODEL);
        // the desk serves its graph: crash-safe take, checkpoints after every node
        p.put("agentspaces.springai.agent.serve[0].name", Desk.SERVING);
        p.put("agentspaces.springai.agent.serve[0].bean", "deskAgent");
        p.put("agentspaces.springai.agent.serve[0].description", "Answers a refund case");
        p.put("agentspaces.springai.agent.serve[0].version", "1.0.0");
        p.put("agentspaces.springai.agent.serve[0].input", Ask.class.getName());
        p.put("agentspaces.springai.agent.serve[0].output", Reply.class.getName());
        p.put("agentspaces.springai.agent.serve[0].space", Desk.DESK);
        p.put("agentspaces.springai.agent.serve[0].lease", System.getProperty("modeldesk.lease", "PT1M"));
        p.put("agentspaces.springai.agent.serve[0].session", "none");
        // guardrails on every model call, tool results included (moment 4)
        p.put("agentspaces.springai.guardrails.enabled", "true");
        p.put("agentspaces.springai.guardrails.checks[0]", "prompt-injection");
        p.put("agentspaces.springai.guardrails.checks[1]", "personal-data:redact");
        p.put("agentspaces.springai.guardrails.screen-tool-results", "true");
        // the rules: the gate on this peer (the graph asks it), and the rules feature on the desk's tool calls
        p.put("agentspaces.rules.gate", "true");
        p.put("agentspaces.rules.space", Desk.CONSTRAINTS);
        p.put("agentspaces.rules.require." + Desk.RULE_BOOK, "Refund");
        // -Dmodeldesk.rules-tool-check=false shows the tools peer's gate refusing on its own (moment 4b, defense in depth)
        p.put("agentspaces.springai.rules.tool-check", System.getProperty("modeldesk.rules-tool-check", "true"));
        return p;
    }

    /** The models peer's properties. */
    public static Map<String, Object> modelsProperties(int port, int seedPort) {
        Map<String, Object> p = group(port, seedPort);
        p.put("agentspaces.springai.model-client.model", Desk.REVIEWER_A);
        p.put("agentspaces.springai.model-server.enabled", "true");
        p.put("agentspaces.springai.model-server.models[0]", Desk.DESK_MODEL);
        p.put("agentspaces.springai.model-server.models[1]", Desk.REVIEWER_A);
        p.put("agentspaces.springai.model-server.card.publish", "true");
        p.put("agentspaces.springai.model-server.card.engine", "provider");
        p.put("agentspaces.springai.agent.serve[0].name", Desk.REVIEW_SPRING);
        p.put("agentspaces.springai.agent.serve[0].bean", "reviewerAgent");
        p.put("agentspaces.springai.agent.serve[0].description", "Reviews whether a refund is fair");
        p.put("agentspaces.springai.agent.serve[0].input", ReviewAsk.class.getName());
        p.put("agentspaces.springai.agent.serve[0].output", Review.class.getName());
        p.put("agentspaces.springai.agent.serve[0].space", Desk.REVIEWS);
        p.put("agentspaces.springai.agent.serve[0].checkpoint", "false");
        p.put("agentspaces.springai.agent.serve[0].session", "none");
        return p;
    }

    /** Starts a desk replica. */
    public static ConfigurableApplicationContext startDesk(int port, int seedPort) {
        return new SpringApplicationBuilder(DeskApp.class).properties(deskProperties(port, seedPort)).run();
    }

    /** Starts the models peer. */
    public static ConfigurableApplicationContext startModels(int port, int seedPort) {
        return new SpringApplicationBuilder(ModelsApp.class).properties(modelsProperties(port, seedPort)).run();
    }

    /**
     * The JVM's control line, one JSON line per answer (moments 2 and 3):
     * <ul>
     *   <li>{@code leave}, {@code rejoin}: the model server withdraws its cards and stops taking (the call in hand
     *       finishing), or publishes them again;</li>
     *   <li>{@code desk-leave}, {@code desk-rejoin}: the desk replica's served agent does the same;</li>
     *   <li>{@code rules}: the rule book versions this JVM's desk gate holds;</li>
     *   <li>{@code refusals}: what the desk's rules feature refused (by kind) and its guardrails' outcomes;</li>
     *   <li>{@code steps <run>}: the run's steps on this replica (the run tree), one JSON line each.</li>
     * </ul>
     */
    static void control(ModelServer models, ConfigurableApplicationContext desk, String replica) {
        FleetAgentServer server = desk.getBean(FleetAgentServer.class);
        ConstraintGates gates = desk.getBean(ConstraintGates.class);
        Thread.ofVirtual().name("control").start(() -> {
            try (java.io.BufferedReader in = new java.io.BufferedReader(new java.io.InputStreamReader(System.in))) {
                String line;
                while ((line = in.readLine()) != null) {
                    switch (line.trim()) {
                        case "leave" -> {
                            boolean drained = models.leave();
                            System.out.println("{\"left\":true,\"drained\":" + drained + ",\"leaves\":" + models.leaves()
                                    + "}");
                        }
                        case "rejoin" -> {
                            models.rejoin();
                            System.out.println("{\"rejoined\":true,\"rejoins\":" + models.rejoins() + "}");
                        }
                        case "desk-leave" -> {
                            boolean drained = server.leave(Desk.SERVING, Duration.ofSeconds(30));
                            System.out.println("{\"deskLeft\":\"" + replica + "\",\"drained\":" + drained + "}");
                        }
                        case "desk-rejoin" -> {
                            server.rejoin(Desk.SERVING);
                            System.out.println("{\"deskRejoined\":\"" + replica + "\"}");
                        }
                        case "rules" -> System.out.println("{\"rules\":\"" + replica + "\",\"versions\":\""
                                + versions(gates.gate(Desk.GROUP)) + "\"}");
                        case String c when c.startsWith("steps ") -> {
                            String run = c.substring("steps ".length()).trim();
                            for (RunSteps.Step step : desk.getBean(RunSteps.class).of(run)) {
                                System.out.println("{\"steps\":\"" + replica + "\",\"run\":\"" + run + "\",\"step\":" + step
                                        + "}");
                            }
                            System.out.println("{\"stepsEnd\":\"" + replica + "\",\"run\":\"" + run + "\"}");
                        }
                        case "refusals" -> {
                            FleetRulesFeature rules = desk.getBeanProvider(FleetRulesFeature.class).getIfAvailable();
                            System.out.println("{\"refusals\":\"" + replica + "\",\"rules\":\""
                                    + (rules == null ? "off" : rules.refused()) + "\",\"guardrails\":\""
                                    + desk.getBean(FleetGuardrails.class).outcomes() + "\"}");
                        }
                        default -> {
                        }
                    }
                }
            } catch (java.io.IOException e) {
                // stdin closed: no more commands
            }
        });
    }

    /** The gate's books as {@code book=version}, comma-separated. */
    static String versions(ai.badmonkey.agentspaces.constraints.ConstraintGate gate) {
        return gate.loaded().stream().map(v -> v.vocabulary().book() + "=" + v.vocabulary().version()).sorted()
                .collect(java.util.stream.Collectors.joining(","));
    }

    public static void main(String[] args) throws InterruptedException {
        String replica = args.length > 0 ? args[0] : "a";
        int port = args.length > 1 ? Integer.parseInt(args[1]) : Desk.DESK_A_PORT;
        int seed = args.length > 2 ? Integer.parseInt(args[2]) : Desk.MODELS_LC4J_PORT;
        List<ConfigurableApplicationContext> apps = new ArrayList<>();
        int modelsPort = 0;
        for (int i = 3; i + 1 < args.length; i++) {
            if (args[i].equals("--with-models")) {
                modelsPort = Integer.parseInt(args[i + 1]);
            }
        }
        if (modelsPort > 0) {
            ConfigurableApplicationContext models;
            try {
                models = startModels(modelsPort, seed);
            } catch (RuntimeException e) {
                e.printStackTrace(); // this JVM logs nothing else: say why the models peer did not start
                throw e;
            }
            apps.add(models);
            System.out.println("{\"ready\":true,\"peer\":\"models-spring\",\"port\":" + modelsPort + ",\"peerId\":\""
                    + models.getBean(FleetContext.class).peerId().value() + "\"}");
        }
        ConfigurableApplicationContext desk;
        try {
            desk = startDesk(port, seed);
        } catch (RuntimeException e) {
            e.printStackTrace(); // this JVM logs nothing else: say why the desk did not start
            throw e;
        }
        apps.add(desk);
        control(modelsPort > 0 ? apps.get(0).getBean(ModelServer.class) : null, desk, replica);
        System.out.println("{\"ready\":true,\"peer\":\"desk-" + replica + "\",\"port\":" + port + ",\"pid\":"
                + ProcessHandle.current().pid() + "}");
        Object lock = new Object();
        synchronized (lock) {
            while (apps.stream().anyMatch(ConfigurableApplicationContext::isActive)) {
                lock.wait(1000);
            }
        }
    }
}
