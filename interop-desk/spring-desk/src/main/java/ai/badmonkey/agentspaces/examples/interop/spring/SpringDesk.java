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
package ai.badmonkey.agentspaces.examples.interop.spring;

import ai.badmonkey.agentspaces.examples.interop.wire.Desk;
import ai.badmonkey.agentspaces.examples.interop.wire.Desk.Advice;
import ai.badmonkey.agentspaces.examples.interop.wire.Desk.Answer;
import ai.badmonkey.agentspaces.examples.interop.wire.Desk.Ask;
import ai.badmonkey.agentspaces.examples.interop.wire.Desk.Classify;
import ai.badmonkey.agentspaces.examples.interop.wire.Desk.Consult;
import ai.badmonkey.agentspaces.examples.interop.wire.Desk.Draft;
import ai.badmonkey.agentspaces.examples.interop.wire.Desk.Topic;
import ai.badmonkey.agentspaces.examples.interop.wire.Desk.Verdict;
import ai.badmonkey.agentspaces.langchain4j.LangChain4jSettings;
import ai.badmonkey.agentspaces.langchain4j.memory.SpaceSessionStore;
import ai.badmonkey.agentspaces.langchain4j.model.StreamRestartPolicy;
import ai.badmonkey.agentspaces.runtime.FleetScheduler;
import ai.badmonkey.agentspaces.spring.SpaceAgent;
import ai.badmonkey.agentspaces.agent.annotation.SpaceTake;
import ai.badmonkey.agentspaces.agent.AgentSpaces;
import ai.badmonkey.agentspaces.springai.FleetContext;
import ai.badmonkey.agentspaces.springai.FleetTaskScheduler;
import io.micrometer.observation.ObservationRegistry;
import org.springframework.ai.chat.prompt.ChatOptions;
import org.springframework.beans.factory.ObjectProvider;
import ai.badmonkey.agentspaces.springai.agent.FleetAgents;
import ai.badmonkey.agentspaces.springai.memory.FleetSessionAdvisors;
import com.embabel.agent.api.annotation.AchievesGoal;
import com.embabel.agent.api.annotation.Action;
import com.embabel.agent.api.common.OperationContext;
import com.embabel.agent.spi.support.springai.SpringAiLlmService;
import dev.langchain4j.memory.chat.MessageWindowChatMemory;
import dev.langchain4j.service.AiServices;
import dev.langchain4j.service.MemoryId;
import dev.langchain4j.service.UserMessage;
import org.springframework.ai.agent.AbstractAgent;
import org.springframework.ai.agent.Agent;
import org.springframework.ai.agent.ExecutionContext;
import org.springframework.ai.agent.ExecutionPipeline;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.chat.memory.ChatMemory;
import org.springframework.ai.chat.model.ChatModel;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.boot.SpringBootConfiguration;
import org.springframework.boot.autoconfigure.EnableAutoConfiguration;
import org.springframework.boot.builder.SpringApplicationBuilder;
import org.springframework.context.ConfigurableApplicationContext;
import org.springframework.context.annotation.Bean;
import org.springframework.core.ParameterizedTypeReference;

import java.time.Duration;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * The first JVM of the interop desk (PLAN.md): one Spring Boot application holding three agent frameworks on one
 * AgentSpaces peer.
 *
 * <ul>
 *   <li><b>Spring AI Agent</b>: the desk, a served agent that classifies the case, answers it with session memory,
 *   consults the specialist and has the guardrail screen the answer.</li>
 *   <li><b>Embabel</b>: the topic classifier, an {@code @Action} the desk calls over the fleet, though it runs here.</li>
 *   <li><b>LangChain4j</b>: the billing specialist, an AI service whose memory is the fleet's session log, so it reads
 *   the desk's turns and adds its own to the same conversation.</li>
 *   <li><b>Spring AI</b>: the model server serving {@value Desk#MODEL}, and the fleet model every framework calls.</li>
 * </ul>
 *
 * The guardrail runs in the other JVM, in Clojure; the desk calls it like any other fleet agent.
 */
public final class SpringDesk {

    /** Embabel's name for its LLM: a role, not a model; the model comes from the group's model card. */
    static final String FLEET_LLM = "fleet";

    private SpringDesk() {
    }

    /**
     * The desk: a Spring AI Agent served agent. Each step is one framework's job: Embabel names the topic, the desk
     * answers in the case's session (its turn lands in the fleet's session log at once, through the fleet's session
     * advisors), LangChain4j continues the same conversation, and Clojure, in the other JVM, screens the draft.
     *
     * <p>The desk writes its turn when it makes it, not through Spring AI Agent's {@code SessionFeature}: that feature
     * appends a run's turns when the run ends, after the turns already in the session, so the specialist's turns,
     * written mid-run, would hide the desk's (README, "What the example found").
     */
    public static final class InteropDesk extends AbstractAgent<Ask, Answer> {
        private final Agent<Classify, Topic> classifier;
        private final Agent<Consult, Advice> specialist;
        private final Agent<Draft, Verdict> guardrail;
        private final ChatClient chat;
        private final AgentSpaces.GroupContext group;

        InteropDesk(ChatModel fleetModel, FleetSessionAdvisors sessions, FleetAgents fleet,
                    AgentSpaces.GroupContext group) {
            super(Desk.SERVING, "Answers a support case", ParameterizedTypeReference.forType(Ask.class),
                    ParameterizedTypeReference.forType(Answer.class), Map.of(), ExecutionPipeline.builder().build());
            this.classifier = fleet.agent("classify", Classify.class, Topic.class);
            this.specialist = fleet.agent("consult", Consult.class, Advice.class);
            this.guardrail = fleet.agent("screen", Draft.class, Verdict.class);
            this.chat = ChatClient.builder(fleetModel).defaultAdvisors(sessions.advisors()).build();
            this.group = group;
        }

        @Override
        protected Answer execute(Ask ask, ExecutionContext context) {
            String session = Desk.session(ask.caseId());
            // Embabel names the topic
            String topic = classifier.result(new Classify(ask.caseId(), ask.text())).output().topic();
            // Spring AI Agent answers in the case's session, on the model the group's model card names
            String model = ModelCards.chat(group, Duration.ofSeconds(30)).name();
            String reply = chat.prompt().user(ask.text()).options(ChatOptions.builder().model(model))
                    .advisors(a -> a.param(ChatMemory.CONVERSATION_ID, session)).call().content();
            // LangChain4j continues the same conversation
            String advice = specialist.result(new Consult(ask.caseId(), session,
                    "As the billing specialist, what should the customer expect?")).output().text();
            // Clojure, in the other JVM, screens the draft before it goes out
            Verdict verdict = guardrail.result(new Draft(ask.caseId(), session, reply + " " + advice)).output();
            return new Answer(ask.caseId(), topic, verdict.text(), verdict.action() + ": " + verdict.note());
        }
    }

    /** The topic classifier, an Embabel agent: its action is served on the fleet as {@code classify}. */
    @com.embabel.agent.api.annotation.Agent(name = "topic-classifier", description = "Names a support case's topic")
    public static class TopicClassifier {

        @Action(description = "Names a case's topic: billing, delivery or account")
        @AchievesGoal(description = "a case's topic")
        public Topic classify(Classify request, OperationContext context) {
            String named = context.ai().withLlm(FLEET_LLM)
                    .generateText("Classify this support case as billing, delivery or account: " + request.text());
            return new Topic(request.caseId(), named.trim().toLowerCase(Locale.ROOT));
        }
    }

    /** The specialist's LangChain4j AI service: the memory id is the case's session, so its memory is the case's log. */
    public interface SpecialistService {
        String advise(@MemoryId String session, @UserMessage String question);
    }

    /** The billing specialist, a LangChain4j AI service on the fleet: it takes a consultation and answers in the case. */
    @SpaceAgent(name = "specialist", description = "A billing specialist who continues a case's conversation",
            goals = {"advise on a case"})
    public static class Specialist {
        private final FleetContext fleet;
        private volatile SpecialistService service;

        Specialist(FleetContext fleet) {
            this.fleet = fleet;
        }

        /** Built on the first consultation, on the model the group's model card names. */
        private SpecialistService service() {
            SpecialistService built = service;
            if (built == null) {
                String model = ModelCards.chat(fleet.group(), Duration.ofSeconds(30)).name();
                // LangChain4j's own fleet model and session store, over this peer's spaces: no second peer
                var chatModel = new ai.badmonkey.agentspaces.langchain4j.model.FleetChatModel(
                        fleet.group().space(Desk.MODELS), fleet.authorizer(), fleet.peerId().value(), model,
                        Duration.ofSeconds(60), StreamRestartPolicy.of(LangChain4jSettings.RestartMode.RESTART),
                        FleetScheduler.virtual("specialist"), List.of());
                var store = new SpaceSessionStore(fleet.group().space(Desk.CONVERSATIONS), Duration.ofHours(24), 0,
                        "specialist");
                built = AiServices.builder(SpecialistService.class).chatModel(chatModel)
                        .chatMemoryProvider(id -> MessageWindowChatMemory.builder().id(id).maxMessages(100)
                                .chatMemoryStore(store).build())
                        .build();
                service = built;
            }
            return built;
        }

        @SpaceTake(space = Desk.WORK, lease = "2m")
        public Advice consult(Consult consult) {
            return new Advice(consult.caseId(), service().advise(consult.session(), consult.question()));
        }
    }

    /** The application: the model, the desk, the classifier and the specialist. */
    @SpringBootConfiguration
    @EnableAutoConfiguration
    public static class SpringDeskApp {
        /** The scripted model the model server serves. */
        @Bean
        ChatModel deskModel() {
            return new DeskModel();
        }

        /** The model server's card for the model it serves: the only place {@code desk-model} is named. */
        @Bean
        ModelCards.Publisher deskModelCard(FleetContext fleet) {
            return new ModelCards.Publisher(fleet, Desk.MODEL);
        }

        /**
         * Embabel's LLM, named by its role: a fleet chat model on the model the group's model card names. Built after
         * the card is published, so on this peer the card is already in discovery.
         */
        @Bean
        SpringAiLlmService fleetLlm(FleetContext fleet, ModelCards.Publisher published,
                                    ai.badmonkey.agentspaces.springai.model.StreamRestartPolicy restart,
                                    FleetTaskScheduler scheduler, ObjectProvider<ObservationRegistry> observations) {
            String model = ModelCards.chat(fleet.group(), Duration.ofSeconds(30)).name();
            var chatModel = new ai.badmonkey.agentspaces.springai.model.FleetChatModel(fleet.group().space(Desk.MODELS),
                    fleet.authorizer(), fleet.peerId().value(), model, Duration.ofSeconds(60), restart,
                    scheduler.scheduler(), observations.getIfAvailable(() -> ObservationRegistry.NOOP));
            // Embabel names its LLM on each request; ask for the card's model instead, keeping Embabel's settings
            return new SpringAiLlmService(FLEET_LLM, "agentspaces", chatModel).withOptionsConverter(
                    (options, name) -> ChatOptions.builder().model(model).temperature(options.getTemperature())
                            .maxTokens(options.getMaxTokens()).topP(options.getTopP()).build());
        }

        @Bean
        TopicClassifier topicClassifier() {
            return new TopicClassifier();
        }

        @Bean
        Specialist specialist(FleetContext fleet) {
            return new Specialist(fleet);
        }

        @Bean
        Agent<Ask, Answer> deskAgent(@Qualifier("fleetChatModel") ChatModel fleet, FleetSessionAdvisors sessions,
                                     FleetAgents agents, FleetContext context) {
            return new InteropDesk(fleet, sessions, agents, context.group());
        }
    }

    /**
     * The application's properties: the group and its spaces, the model server and client, session memory, the served
     * desk, and the Embabel bridge.
     *
     * @param port     the port to listen on
     * @param seedPort a member's port, or 0 to found the group
     * @return the properties
     */
    public static Map<String, Object> properties(int port, int seedPort) {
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
        List<String> spaces = List.of(Desk.DESK, Desk.WORK, Desk.MODELS, Desk.CONVERSATIONS, Desk.TOPICS, Desk.CHECKPOINTS);
        for (int i = 0; i < spaces.size(); i++) {
            p.put("agentspaces.groups[0].spaces[" + i + "].name", spaces.get(i));
        }
        p.put("agentspaces.springai.model-server.enabled", "true");
        p.put("agentspaces.springai.model-server.models[0]", Desk.MODEL);
        // No default model: every caller asks for the model its model card names.
        p.put("agentspaces.springai.model-client.enabled", "true");
        p.put("agentspaces.springai.memory.enabled", "true");
        p.put("agentspaces.springai.agent.serve[0].name", Desk.SERVING);
        p.put("agentspaces.springai.agent.serve[0].bean", "deskAgent");
        p.put("agentspaces.springai.agent.serve[0].input", Ask.class.getName());
        p.put("agentspaces.springai.agent.serve[0].output", Answer.class.getName());
        p.put("agentspaces.springai.agent.serve[0].space", Desk.DESK);
        p.put("agentspaces.springai.agent.serve[0].lease", "PT2M");
        // The desk writes its own turns as it makes them; SessionFeature would append them only when the run ends.
        p.put("agentspaces.springai.agent.serve[0].session", "none");
        p.put("agentspaces.embabel.action-space", Desk.WORK);
        p.put("agentspaces.embabel.remote-action-timeout-millis", "120000");
        p.put("agentspaces.embabel.deploy-poll-millis", "250");
        p.put("embabel.models.default-llm", FLEET_LLM);
        return p;
    }

    /** Starts the first JVM's application. */
    public static ConfigurableApplicationContext start(int port, int seedPort) {
        return new SpringApplicationBuilder(SpringDeskApp.class).properties(properties(port, seedPort))
                .run("--embabel.models.default-llm=" + FLEET_LLM);
    }

    /**
     * Runs the first JVM: {@code SpringDesk <port> [seed port]}. It founds the group unless given a seed.
     */
    public static void main(String[] args) throws InterruptedException {
        int port = args.length > 0 ? Integer.parseInt(args[0]) : 7710;
        int seed = args.length > 1 ? Integer.parseInt(args[1]) : 0;
        ConfigurableApplicationContext app = start(port, seed);
        System.out.println("{\"ready\":true,\"jvm\":\"spring\",\"port\":" + port + "}");
        Object lock = new Object();
        app.addApplicationListener(event -> {
            if (event instanceof org.springframework.context.event.ContextClosedEvent) {
                synchronized (lock) {
                    lock.notifyAll();
                }
            }
        });
        synchronized (lock) {
            while (app.isActive()) {
                lock.wait(1000);
            }
        }
    }
}
