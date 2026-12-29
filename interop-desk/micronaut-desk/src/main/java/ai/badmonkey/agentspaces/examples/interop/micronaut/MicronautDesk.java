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
package ai.badmonkey.agentspaces.examples.interop.micronaut;

import ai.badmonkey.agentspaces.examples.interop.wire.Desk;
import ai.badmonkey.agentspaces.micronaut.FleetContext;
import io.micronaut.context.ApplicationContext;
import io.micronaut.context.annotation.Context;
import io.micronaut.context.annotation.Factory;
import io.micronaut.runtime.Micronaut;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * The second JVM of the interop desk (README.md): one Micronaut application holding three ways of programming the fleet on
 * one AgentSpaces peer: the conversation history (Micronaut, over LangChain4j memory), the topic cloud (Groovy) and
 * the guardrail (Clojure).
 */
@Factory
public class MicronautDesk {

    /** The Groovy topic counter, eager ({@code @Context}) so its subscription on {@code conversations} starts at boot. */
    @Context
    TopicCounter topicCounter(FleetContext fleet) {
        return new TopicCounter(fleet.group().space(Desk.CONVERSATIONS), fleet.group().space(Desk.TOPICS));
    }

    /**
     * The application's properties: the group and its spaces, the session log as LangChain4j memory, and the HTTP port.
     *
     * @param port     the port to listen on
     * @param seedPort a member's port
     * @param httpPort the HTTP port of the history and the topic cloud
     * @return the properties
     */
    public static Map<String, Object> properties(int port, int seedPort, int httpPort) {
        Map<String, Object> p = new HashMap<>();
        p.put("agentspaces.security.profile", "dev-local");
        p.put("agentspaces.bind", "127.0.0.1:" + port);
        p.put("agentspaces.groups[0].name", Desk.GROUP);
        p.put("agentspaces.groups[0].founding", Desk.FOUNDING);
        if (seedPort > 0) {
            p.put("agentspaces.groups[0].seeds[0]", "127.0.0.1:" + seedPort);
        }
        List<String> spaces = List.of(Desk.DESK, Desk.WORK, Desk.SPECIALIST, Desk.GUARDRAIL, Desk.MODELS,
                Desk.CONVERSATIONS, Desk.TOPICS, Desk.CHECKPOINTS);
        for (int i = 0; i < spaces.size(); i++) {
            p.put("agentspaces.groups[0].spaces[" + i + "].name", spaces.get(i));
        }
        p.put("agentspaces.micronaut.langchain4j.memory.enabled", "true");
        p.put("agentspaces.micronaut.langchain4j.memory.space", Desk.CONVERSATIONS);
        p.put("agentspaces.micronaut.langchain4j.tools.enabled", "false");
        p.put("micronaut.server.host", "127.0.0.1");
        p.put("micronaut.server.port", String.valueOf(httpPort));
        return p;
    }

    /** Starts the second JVM's application. */
    public static ApplicationContext start(int port, int seedPort, int httpPort) {
        return Micronaut.build(new String[0]).mainClass(MicronautDesk.class).properties(properties(port, seedPort, httpPort)).start();
    }

    /** Runs the second JVM: {@code MicronautDesk <port> <seed port> <http port>}. */
    public static void main(String[] args) {
        int port = args.length > 0 ? Integer.parseInt(args[0]) : 7728;
        int seed = args.length > 1 ? Integer.parseInt(args[1]) : 7727;
        int http = args.length > 2 ? Integer.parseInt(args[2]) : 8711;
        start(port, seed, http);
        System.out.println("{\"ready\":true,\"jvm\":\"micronaut\",\"port\":" + port + ",\"http\":" + http + "}");
    }
}
