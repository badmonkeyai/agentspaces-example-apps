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

package ai.badmonkey.agentspaces.examples.modeldesk.micronaut;

import ai.badmonkey.agentspaces.discovery.ModelCardPublisher;
import ai.badmonkey.agentspaces.examples.modeldesk.wire.Desk;
import ai.badmonkey.agentspaces.langchain4j.model.ModelServer;
import ai.badmonkey.agentspaces.langchain4j.usage.FleetUsageListener;
import ai.badmonkey.agentspaces.micronaut.FleetContext;
import dev.langchain4j.model.chat.ChatModel;
import io.micronaut.context.ApplicationContext;
import io.micronaut.context.annotation.Bean;
import io.micronaut.context.annotation.Context;
import io.micronaut.context.annotation.Factory;
import io.micronaut.runtime.Micronaut;
import jakarta.inject.Named;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * The model desk's third JVM (PLAN.md, "Who does what"): the group's seed, never stopped. It serves
 * {@value Desk#DESK_MODEL} and {@value Desk#REVIEWER_B} with LangChain4j and publishes their model cards, reviews with
 * LangChain4j, and runs the tools in Clojure behind the rule gate: the refund rule's required book, and the desk's bound,
 * single-use approvals.
 *
 * <p>{@code MicronautDesk <port> [seed port]}
 */
@Factory
public class MicronautDesk {

    /** The scripted model for the desk's model. */
    @Context
    @Named("scriptedDesk")
    ChatModel scriptedDesk(FleetUsageListener usage) {
        return new ScriptedLc4jModel(Desk.DESK_MODEL, List.of(usage));
    }

    /** The scripted model for this JVM's reviewer. */
    @Context
    @Named("scriptedReviewer")
    ChatModel scriptedReviewer(FleetUsageListener usage) {
        return new ScriptedLc4jModel(Desk.REVIEWER_B, List.of(usage));
    }

    /**
     * The LangChain4j model server's cards: published, refreshed, withdrawn when the server leaves and published again
     * when it rejoins (srad/springai-callback-updates.md SCU-C-02). Micronaut has no property for them, so the
     * application ties the core publisher to the server here.
     */
    @Context
    @Bean(preDestroy = "close")
    ModelCardPublisher modelCards(FleetContext fleet, ModelServer server) {
        var group = fleet.group();
        ModelCardPublisher cards = new ModelCardPublisher(fleet.identity(), group.id(), group.discovery(), server.models(),
                ModelCardPublisher.Details.of("chat"), null, group.clock());
        server.cards(cards);
        return cards;
    }

    /** The application's properties. */
    public static Map<String, Object> properties(int port, int seedPort) {
        Map<String, Object> p = new HashMap<>();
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
        // the LangChain4j model server, serving the desk's model as the Spring one does, and this JVM's reviewer model
        p.put("agentspaces.micronaut.langchain4j.model-server.enabled", "true");
        p.put("agentspaces.micronaut.langchain4j.model-server.models[0]", Desk.DESK_MODEL);
        p.put("agentspaces.micronaut.langchain4j.model-server.models[1]", Desk.REVIEWER_B);
        p.put("agentspaces.micronaut.langchain4j.model-server.model-beans." + Desk.DESK_MODEL, "scriptedDesk");
        p.put("agentspaces.micronaut.langchain4j.model-server.model-beans." + Desk.REVIEWER_B, "scriptedReviewer");
        p.put("agentspaces.micronaut.langchain4j.model-client.enabled", "true");
        p.put("agentspaces.micronaut.langchain4j.model-client.model", Desk.REVIEWER_B);
        p.put("agentspaces.micronaut.langchain4j.tools.enabled", "false");
        // one ModelUsage per model call, under the caller's run (ModelRequest.run)
        p.put("agentspaces.micronaut.langchain4j.usage.enabled", "true");
        p.put("agentspaces.micronaut.langchain4j.usage.metrics-space", Desk.USAGE);
        // the rule gate: a refund is written only as the refunds book says, and the book is required
        p.put("agentspaces.rules.gate", "true");
        p.put("agentspaces.rules.space", Desk.CONSTRAINTS);
        p.put("agentspaces.rules.require." + Desk.RULE_BOOK, "Refund");
        p.put("micronaut.server.port", "-1");
        return p;
    }

    /** Starts the application. */
    public static ApplicationContext start(int port, int seedPort) {
        return Micronaut.build(new String[0]).mainClass(MicronautDesk.class).properties(properties(port, seedPort)).start();
    }

    /** The control line: {@code rules} answers the rule book versions the tools peer's gate holds (moment 3). */
    static void control(ai.badmonkey.agentspaces.micronaut.RulesGates gates) {
        Thread.ofVirtual().name("control").start(() -> {
            try (java.io.BufferedReader in = new java.io.BufferedReader(new java.io.InputStreamReader(System.in))) {
                String line;
                while ((line = in.readLine()) != null) {
                    if (line.trim().equals("rules")) {
                        String versions = gates.gate(Desk.GROUP).loaded().stream()
                                .map(v -> v.vocabulary().book() + "=" + v.vocabulary().version()).sorted()
                                .collect(java.util.stream.Collectors.joining(","));
                        System.out.println("{\"rules\":\"tools\",\"versions\":\"" + versions + "\"}");
                    }
                }
            } catch (java.io.IOException e) {
                // stdin closed: no more commands
            }
        });
    }

    public static void main(String[] args) {
        int port = args.length > 0 ? Integer.parseInt(args[0]) : Desk.MODELS_LC4J_PORT;
        int seed = args.length > 1 ? Integer.parseInt(args[1]) : 0;
        ApplicationContext app = start(port, seed);
        System.out.println("{\"ready\":true,\"peer\":\"models-lc4j\",\"port\":" + port + ",\"peerId\":\""
                + app.getBean(FleetContext.class).peerId().value() + "\"}");
        control(app.getBean(ai.badmonkey.agentspaces.micronaut.RulesGates.class));
    }
}
