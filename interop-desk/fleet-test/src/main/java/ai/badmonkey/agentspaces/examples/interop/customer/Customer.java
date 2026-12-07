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
package ai.badmonkey.agentspaces.examples.interop.customer;

import ai.badmonkey.agentspaces.examples.interop.wire.Desk;
import ai.badmonkey.agentspaces.examples.interop.wire.Desk.Answer;
import ai.badmonkey.agentspaces.examples.interop.wire.Desk.Ask;
import ai.badmonkey.agentspaces.runtime.FleetRuntime;
import ai.badmonkey.agentspaces.runtime.PropertiesLoader;
import ai.badmonkey.agentspaces.springai.agent.FleetAgents;
import ai.badmonkey.agentspaces.springai.agent.FleetCallEvent;
import io.spring.streamsource.Source;
import org.springframework.ai.agent.AgentEvent;
import org.springframework.ai.agent.AgentRun;
import org.springframework.ai.agent.RunEvent;

import java.time.Duration;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;

/**
 * The customer: a plain peer, no framework, that joins the desk's group and asks one question. It calls the desk as a
 * Spring AI Agent fleet agent in the case's session ({@code case-<id>}, or a caller-chosen session), so every turn of
 * the case lands in one conversation, and reads the call's progress as it happens from the run's event stream, a
 * stream-source {@code Source<AgentEvent>}. Used by the fleet test and by {@code run-demo.sh}.
 */
public final class Customer {

    private Customer() {
    }

    /** A peer's properties: the desk's group, seeded at {@code seedPort}. */
    public static Map<String, Object> properties(int port, int seedPort) {
        Map<String, Object> p = new HashMap<>();
        p.put("agentspaces.security.profile", "dev-local");
        p.put("agentspaces.bind", "127.0.0.1:" + port);
        p.put("agentspaces.groups[0].name", Desk.GROUP);
        p.put("agentspaces.groups[0].founding", Desk.FOUNDING);
        p.put("agentspaces.groups[0].seeds[0]", "127.0.0.1:" + seedPort);
        List<String> spaces = List.of(Desk.DESK, Desk.WORK, Desk.SPECIALIST, Desk.GUARDRAIL, Desk.MODELS,
                Desk.CONVERSATIONS, Desk.TOPICS);
        for (int i = 0; i < spaces.size(); i++) {
            p.put("agentspaces.groups[0].spaces[" + i + "].name", spaces.get(i));
        }
        return p;
    }

    /**
     * Waits until the desk and every agent it calls are on the group's cards, then asks the desk in the default
     * session ({@code case-<caseId>}) and follows the call through the run's events.
     */
    public static Answer ask(FleetRuntime peer, Ask ask, Duration within, Consumer<FleetCallEvent> onCall)
            throws Exception {
        return ask(peer, ask, Desk.session(ask.caseId()), within, onCall);
    }

    /**
     * Waits until the desk and every agent it calls are on the group's cards, then asks the desk in the named session
     * and follows the call through the run's events.
     *
     * @param peer    a peer in the desk's group
     * @param ask     the question
     * @param session the conversation session id carried in {@code aspace.session}
     * @param within  how long to wait for the cards
     * @param onCall  each stage of the fleet call as it happens: written, claimed, completed
     * @return the desk's answer
     */
    public static Answer ask(FleetRuntime peer, Ask ask, String session, Duration within,
                             Consumer<FleetCallEvent> onCall) throws Exception {
        return ask(peer, Desk.SERVING, ask, session, within, onCall);
    }

    /**
     * Asks a named desk: {@link Desk#SERVING}, the graph desk, or {@link Desk#SIMPLE_SERVING}, the same desk in four
     * lines.
     *
     * @param peer    a peer in the desk's group
     * @param desk    the served desk's name
     * @param ask     the question
     * @param session the conversation session id carried in {@code aspace.session}
     * @param within  how long to wait for the cards
     * @param onCall  each stage of the fleet call as it happens: written, claimed, completed
     * @return the desk's answer
     */
    public static Answer ask(FleetRuntime peer, String desk, Ask ask, String session, Duration within,
                             Consumer<FleetCallEvent> onCall) throws Exception {
        FleetAgents agents = FleetAgents.over(peer.context().group(), peer.identity().peerId())
                .timeout(Duration.ofSeconds(120));
        long deadline = System.nanoTime() + within.toNanos();
        // the desk (Spring AI Agent), the classifier (Embabel), the specialist (LangChain4j), the guardrail (Clojure)
        List<Class<?>> outputs = List.of(Answer.class, Desk.Topic.class, Desk.Advice.class, Desk.Verdict.class);
        while (!outputs.stream().allMatch(type -> !agents.producing(type).isEmpty())) {
            if (System.nanoTime() > deadline) {
                throw new IllegalStateException("the desk's agents are not all on the group's cards within " + within);
            }
            Thread.sleep(250);
        }
        Answer answer = null;
        try (AgentRun<Answer> run = agents.agent(desk, Ask.class, Answer.class)
                .inSession(session).run(ask)) {
            // one consumer pulls the run's events, a plain blocking loop on a virtual-thread-friendly Source
            Source<AgentEvent> events = run.events();
            while (events.receiveNext()) {
                switch (events.next()) {
                    case FleetCallEvent call -> onCall.accept(call);
                    case RunEvent.RunCompletedEvent done -> answer = (Answer) done.output();
                    case RunEvent.RunFailedEvent failed -> throw failed.error();
                    default -> {
                    }
                }
            }
        }
        if (answer == null) {
            throw new IllegalStateException("the desk's run ended without an answer");
        }
        return answer;
    }

    /** {@code Customer <port> <seedPort> <caseId> <customer> <text> [desk]}: asks once and prints the answer. */
    public static void main(String[] args) throws Exception {
        if (args.length < 5) {
            System.err.println("usage: Customer <port> <seedPort> <caseId> <customer> <text> [desk]");
            System.exit(2);
        }
        int port = Integer.parseInt(args[0]);
        int seed = Integer.parseInt(args[1]);
        Ask ask = new Ask(args[2], args[3], args[4]);
        try (FleetRuntime peer = FleetRuntime.start(PropertiesLoader.flat(properties(port, seed)))) {
            String desk = args.length > 5 ? args[5] : Desk.SERVING;
            Answer answer = ask(peer, desk, ask, Desk.session(ask.caseId()), Duration.ofSeconds(90), call -> System.out.printf("  %-9s %s%s%n",
                    call.kind().name().toLowerCase(java.util.Locale.ROOT), call.agent(),
                    call.detail().isEmpty() ? "" : " (" + call.detail() + ")"));
            System.out.println("topic   : " + answer.topic());
            System.out.println("answer  : " + answer.text());
            System.out.println("verdict : " + answer.verdict());
        }
    }
}
