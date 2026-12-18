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

import ai.badmonkey.agentspaces.examples.modeldesk.wire.Desk;
import ai.badmonkey.agentspaces.langchain4j.usage.FleetUsageListener;
import ai.badmonkey.agentspaces.micronaut.FleetContext;
import ai.badmonkey.agentspaces.micronaut.RulesGates;
import dev.langchain4j.model.chat.ChatModel;
import io.micronaut.context.ApplicationContext;
import io.micronaut.context.annotation.Context;
import io.micronaut.context.annotation.Factory;
import io.micronaut.runtime.Micronaut;
import jakarta.inject.Named;

import java.util.List;
import java.util.Map;

/**
 * The model desk's third JVM (PLAN.md, "Who does what"): the group's seed, never stopped. It serves
 * {@value Desk#DESK_MODEL} and {@value Desk#REVIEWER_B} with LangChain4j and publishes their model cards, reviews with
 * LangChain4j, and runs the tools in Clojure behind the rule gate: the refund rule's required book, and the desk's bound,
 * single-use approvals.
 *
 * <p>{@code MicronautDesk <port>}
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

    /** Starts the application: its configuration is in {@code application.yml}. */
    public static ApplicationContext start(int port) {
        return Micronaut.build(new String[0]).mainClass(MicronautDesk.class).properties(Map.<String, Object>of("modeldesk.port", port)).start();
    }

    public static void main(String[] args) {
        int port = args.length > 0 ? Integer.parseInt(args[0]) : Desk.MODELS_LC4J_PORT;
        ApplicationContext app = start(port);
        System.out.println("{\"ready\":true,\"peer\":\"models-lc4j\",\"port\":" + port + ",\"peerId\":\""
                + app.getBean(FleetContext.class).peerId().value() + "\"}");
        Control.listen(app.getBean(RulesGates.class));
    }
}
