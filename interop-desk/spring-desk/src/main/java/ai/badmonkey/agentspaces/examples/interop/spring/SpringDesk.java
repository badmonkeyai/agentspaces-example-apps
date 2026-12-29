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

import ai.badmonkey.agentspaces.agent.annotation.SpaceTake;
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
import ai.badmonkey.agentspaces.langchain4j.worker.TakeLeaseListener;
import ai.badmonkey.agentspaces.runtime.FleetScheduler;
import ai.badmonkey.agentspaces.spring.SpaceAgent;
import ai.badmonkey.agentspaces.springai.FleetContext;
import ai.badmonkey.agentspaces.springai.agent.FleetAgents;
import ai.badmonkey.agentspaces.springai.memory.FleetSessionAdvisors;
import ai.badmonkey.agentspaces.springai.model.FleetChatOptions;
import ai.badmonkey.agentspaces.springai.model.ModelCards;
import ai.badmonkey.agentspaces.springai.worker.TakeLeaseAdvisor;
import com.embabel.agent.api.annotation.AchievesGoal;
import com.embabel.agent.api.annotation.Action;
import com.embabel.agent.api.common.OperationContext;
import com.embabel.agent.spi.support.springai.SpringAiLlmService;
import dev.langchain4j.memory.chat.MessageWindowChatMemory;
import dev.langchain4j.service.AiServices;
import dev.langchain4j.service.MemoryId;
import dev.langchain4j.service.UserMessage;
import org.springframework.ai.agent.Agent;
import org.springframework.ai.agent.AbstractAgent;
import org.springframework.ai.agent.ExecutionContext;
import org.springframework.ai.agent.ExecutionPipeline;
import org.springframework.ai.agent.graph.GraphAgent;
import org.springframework.ai.agent.graph.builtins.AgentNodes;
import org.springframework.ai.agent.serialization.SerializableStorage;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.chat.model.ChatModel;
import org.springframework.ai.session.advisor.SessionMemoryAdvisor;
import org.springframework.ai.graph.Graph;
import org.springframework.ai.graph.Node;
import org.springframework.beans.factory.DisposableBean;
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
 * The first JVM of the interop desk (README.md): one Spring Boot application holding three agent frameworks on one
 * AgentSpaces peer.
 *
 * <ul>
 *   <li><b>Spring AI Agent</b>: the desk, a served {@link GraphAgent} that checkpoints each node boundary, classifies
 *   the case, answers it with session memory and take-lease renewal, consults the specialist, and has the guardrail
 *   screen the answer.</li>
 *   <li><b>Embabel</b>: the topic classifier, an {@code @Action} the desk calls over the fleet, though it runs here.</li>
 *   <li><b>LangChain4j</b>: the specialist, an AI service whose memory is the fleet's session log and whose take lease
 *   is renewed by {@link TakeLeaseListener}.</li>
 *   <li><b>Spring AI</b>: the model server serving {@value Desk#MODEL} and publishing its signed
 *   {@link ai.badmonkey.agentspaces.api.ad.ModelCard}, plus the fleet model every framework calls.</li>
 * </ul>
 *
 * The guardrail runs in the other JVM, in Clojure; the desk calls it like any other fleet agent.
 */
public final class SpringDesk {

    /** Embabel's name for its LLM: a role, not a model; the model comes from the group's authorized model card. */
    public static final String FLEET_LLM = "fleet";

    /** Per-case state persisted in Spring AI Agent's {@link SerializableStorage} across checkpointed nodes. */
    public record CaseState(String caseId, String customer, String text, String session) {
    }

    private static final SerializableStorage.Key<CaseState> KEY_CASE =
            SerializableStorage.Key.of("interop.case", CaseState.class);
    private static final SerializableStorage.Key<String> KEY_TOPIC =
            SerializableStorage.Key.of("interop.topic", String.class);
    private static final SerializableStorage.Key<String> KEY_REPLY =
            SerializableStorage.Key.of("interop.reply", String.class);

    private SpringDesk() {
    }

    /**
     * Builds the desk as a Spring AI Agent {@link GraphAgent}:
     * {@code intake -> classify -> answer -> consult -> prepare-draft -> guard -> finish}.
     *
     * <p>Every fleet call is a first-class {@link AgentNodes#subAgent} node so {@code FleetLeaseFeature},
     * {@code CheckpointFeature}, {@code FleetObservationFeature}, {@code aspace.correlation}, and graph fingerprinting
     * all operate natively.
     *
     * <p>The desk writes its own turn in {@code answer} through {@link FleetSessionAdvisors} rather than
     * {@code SessionFeature} because SAA 0.8.0's {@code SessionFeature} appends by count at run completion (SRAD
     * §10.17); the caller's {@code aspace.session} tag is still preserved on {@code RunIdentification.sessionId()}.
     */
    public static Agent<Ask, Answer> desk(ChatClient chat, FleetAgents fleet, FleetContext fleetContext) {
        Agent<Classify, Topic> classifier = fleet.agent("classify", Classify.class, Topic.class);
        Agent<Consult, Advice> specialist = fleet.agent("consult", Consult.class, Advice.class);
        Agent<Draft, Verdict> guardrail = fleet.agent("screen", Draft.class, Verdict.class);

        Graph<Ask, Answer> graph = Graph.builder().inputType(Ask.class).outputType(Answer.class).build(g -> {
            Node<Ask, Classify> intake = Node.builder("intake").inputType(Ask.class).outputType(Classify.class)
                    .action(ExecutionContext.class, (ask, ctx) -> {
                        String tagged = ctx.getRunId().sessionId();
                        String session = tagged != null && !tagged.isBlank()
                                && !tagged.equals(ctx.getRunId().runId()) ? tagged : Desk.session(ask.caseId());
                        ctx.getStorage().set(KEY_CASE,
                                new CaseState(ask.caseId(), ask.customer(), ask.text(), session));
                        return new Classify(ask.caseId(), ask.text());
                    }).build();

            Node<Classify, Topic> classify = AgentNodes.subAgent("classify", classifier);

            Node<Topic, Consult> answer = Node.builder("answer").inputType(Topic.class).outputType(Consult.class)
                    .action(ExecutionContext.class, (topic, ctx) -> {
                        CaseState state = ctx.getStorage().get(KEY_CASE);
                        ctx.getStorage().set(KEY_TOPIC, topic.topic());
                        String model = ModelCards.resolve(fleetContext, "chat", Duration.ofSeconds(30)).name();
                        String reply = chat.prompt().user(state.text())
                                .options(FleetChatOptions.builder().model(model))
                                .advisors(a -> a.param(SessionMemoryAdvisor.SESSION_ID_CONTEXT_KEY, state.session()))
                                .call().content();
                        ctx.getStorage().set(KEY_REPLY, reply);
                        return new Consult(state.caseId(), state.session(),
                                "As the " + topic.topic() + " specialist, what should the customer expect?");
                    }).build();

            Node<Consult, Advice> consult = AgentNodes.subAgent("consult", specialist);

            Node<Advice, Draft> prepareDraft = Node.builder("prepare-draft").inputType(Advice.class)
                    .outputType(Draft.class).action(ExecutionContext.class, (advice, ctx) -> {
                        CaseState state = ctx.getStorage().get(KEY_CASE);
                        String reply = ctx.getStorage().get(KEY_REPLY);
                        return new Draft(state.caseId(), state.session(), reply + " " + advice.text(), 4);
                    }).build();

            Node<Draft, Verdict> guard = AgentNodes.subAgent("guard", guardrail);

            Node<Verdict, Answer> finish = Node.builder("finish").inputType(Verdict.class)
                    .outputType(Answer.class).action(ExecutionContext.class, (verdict, ctx) -> {
                        String topic = ctx.getStorage().get(KEY_TOPIC);
                        return new Answer(verdict.caseId(), topic, verdict.text(),
                                verdict.action() + ": " + verdict.note());
                    }).build();

            g.edge(g.start, intake);
            g.edge(intake, classify);
            g.edge(classify, answer);
            g.edge(answer, consult);
            g.edge(consult, prepareDraft);
            g.edge(prepareDraft, guard);
            g.edge(guard, finish);
            g.edge(finish, g.end);
        });
        return GraphAgent.builder(graph).name(Desk.SERVING).description("Answers a support case").build();
    }

    /**
     * The same desk in four lines: a Spring AI Agent {@link AbstractAgent}, served beside the graph desk as
     * {@value Desk#SIMPLE_SERVING}. Each line is one framework's job. It keeps no checkpoints between its lines, so a
     * replica that dies mid-case starts the case again, where the graph desk resumes after its last step.
     */
    public static final class SimpleDesk extends AbstractAgent<Ask, Answer> {
        private final Agent<Classify, Topic> classifier;
        private final Agent<Consult, Advice> specialist;
        private final Agent<Draft, Verdict> guardrail;
        private final ChatClient chat;
        private final FleetContext fleet;

        SimpleDesk(ChatClient chat, FleetAgents agents, FleetContext fleet) {
            super(Desk.SIMPLE_SERVING, "Answers a support case, in four lines",
                    ParameterizedTypeReference.forType(Ask.class), ParameterizedTypeReference.forType(Answer.class),
                    Map.of(), ExecutionPipeline.builder().build());
            this.classifier = agents.agent("classify", Classify.class, Topic.class);
            this.specialist = agents.agent("consult", Consult.class, Advice.class);
            this.guardrail = agents.agent("screen", Draft.class, Verdict.class);
            this.chat = chat;
            this.fleet = fleet;
        }

        @Override
        protected Answer execute(Ask ask, ExecutionContext context) {
            String session = Desk.session(ask.caseId());
            String model = ModelCards.resolve(fleet, "chat", Duration.ofSeconds(30)).name();
            // Embabel names the topic
            String topic = classifier.result(new Classify(ask.caseId(), ask.text())).output().topic();
            // Spring AI answers in the case's session, on the model the group's model card names
            String reply = chat.prompt().user(ask.text()).options(FleetChatOptions.builder().model(model))
                    .advisors(a -> a.param(SessionMemoryAdvisor.SESSION_ID_CONTEXT_KEY, session)).call().content();
            // LangChain4j continues the same conversation
            String advice = specialist.result(new Consult(ask.caseId(), session,
                    "As the " + topic + " specialist, what should the customer expect?")).output().text();
            // Clojure, in the other JVM, screens the draft once the conversation's 4 turns have reached it
            Verdict verdict = guardrail.result(new Draft(ask.caseId(), session, reply + " " + advice, 4)).output();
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

    /**
     * The specialist, a LangChain4j AI service on the fleet: takes a consultation from its dedicated
     * {@value Desk#SPECIALIST} space, renews its take lease through {@link TakeLeaseListener}, and closes its
     * {@link FleetScheduler} on context shutdown.
     */
    @SpaceAgent(name = "specialist", description = "A domain specialist who continues a case's conversation",
            goals = {"advise on a case"})
    public static class Specialist implements DisposableBean {
        private final FleetContext fleet;
        private volatile FleetScheduler scheduler;
        private volatile SpecialistService service;

        Specialist(FleetContext fleet) {
            this.fleet = fleet;
        }

        /** Built once on the first consultation, on the model the group's authorized model card names. */
        private SpecialistService service() {
            SpecialistService built = service;
            if (built == null) {
                synchronized (this) {
                    built = service;
                    if (built == null) {
                        String model = ModelCards.resolve(fleet, "chat", Duration.ofSeconds(30)).name();
                        FleetScheduler sched = FleetScheduler.virtual("specialist");
                        this.scheduler = sched;
                        TakeLeaseListener lease = new TakeLeaseListener(sched, Duration.ofSeconds(30));
                        var chatModel = new ai.badmonkey.agentspaces.langchain4j.model.FleetChatModel(
                                fleet.requiredSpace(Desk.MODELS, "specialist.models"), fleet.authorizer(),
                                fleet.peerId().value(), model, Duration.ofSeconds(60),
                                StreamRestartPolicy.of(LangChain4jSettings.RestartMode.RESTART),
                                sched, List.of(lease));
                        var store = new SpaceSessionStore(
                                fleet.requiredSpace(Desk.CONVERSATIONS, "specialist.conversations"),
                                Duration.ofHours(24), 0, "specialist");
                        built = AiServices.builder(SpecialistService.class).chatModel(chatModel)
                                .chatMemoryProvider(id -> MessageWindowChatMemory.builder().id(id).maxMessages(100)
                                        .chatMemoryStore(store).build())
                                .build();
                        service = built;
                    }
                }
            }
            return built;
        }

        @SpaceTake(space = Desk.SPECIALIST, lease = "2m")
        public Advice consult(Consult consult) {
            return new Advice(consult.caseId(), service().advise(consult.session(), consult.question()));
        }

        @Override
        public void destroy() {
            FleetScheduler sched = this.scheduler;
            if (sched != null) {
                sched.close();
            }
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

        /**
         * Embabel's LLM, named by its role: reuses the auto-configured {@code fleetChatModel} bean and resolves the
         * group's authorized chat {@code ModelCard} lazily on each request (so it works whether the model server runs
         * in this JVM or on a remote peer), preserving {@link FleetChatOptions}.
         */
        @Bean
        SpringAiLlmService fleetLlm(@Qualifier("fleetChatModel") ChatModel fleetChatModel, FleetContext fleet) {
            return new SpringAiLlmService(FLEET_LLM, "agentspaces", fleetChatModel).withOptionsConverter(
                    (options, name) -> {
                        String model = ModelCards.resolve(fleet, "chat", Duration.ofSeconds(30)).name();
                        return FleetChatOptions.builder()
                                .model(model)
                                .temperature(options.getTemperature())
                                .maxTokens(options.getMaxTokens())
                                .topP(options.getTopP())
                                .topK(options.getTopK())
                                .frequencyPenalty(options.getFrequencyPenalty())
                                .presencePenalty(options.getPresencePenalty())
                                .build();
                    });
        }


        @Bean
        TopicClassifier topicClassifier() {
            return new TopicClassifier();
        }

        @Bean
        Specialist specialist(FleetContext fleet) {
            return new Specialist(fleet);
        }

        /** Both desks' chat: the fleet model, the take's lease renewed per call, and the fleet's session memory. */
        @Bean
        ChatClient deskChat(@Qualifier("fleetChatModel") ChatModel fleetChatModel, TakeLeaseAdvisor takeLease,
                            FleetSessionAdvisors sessions) {
            return ChatClient.builder(fleetChatModel).defaultAdvisors(takeLease).defaultAdvisors(sessions.advisors())
                    .build();
        }

        @Bean
        Agent<Ask, Answer> deskAgent(ChatClient deskChat, FleetAgents agents, FleetContext context) {
            return desk(deskChat, agents, context);
        }

        @Bean
        Agent<Ask, Answer> simpleDeskAgent(ChatClient deskChat, FleetAgents agents, FleetContext context) {
            return new SimpleDesk(deskChat, agents, context);
        }
    }

    /**
     * The application's properties: the group and its spaces, the model server (with ModelCard publication) and
     * client, session memory, the served desk, and the Embabel bridge.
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
        List<String> spaces = List.of(Desk.DESK, Desk.WORK, Desk.SPECIALIST, Desk.GUARDRAIL, Desk.MODELS,
                Desk.CONVERSATIONS, Desk.TOPICS, Desk.CHECKPOINTS);
        for (int i = 0; i < spaces.size(); i++) {
            p.put("agentspaces.groups[0].spaces[" + i + "].name", spaces.get(i));
        }
        p.put("agentspaces.springai.model-server.enabled", "true");
        p.put("agentspaces.springai.model-server.models[0]", Desk.MODEL);
        // Publish a ModelCard for desk-model; the desk, Embabel and LangChain4j look the model up by it.
        p.put("agentspaces.springai.model-server.card.publish", "true");
        p.put("agentspaces.springai.model-server.card.licence", "Apache-2.0");
        p.put("agentspaces.springai.model-server.card.engine", "provider");
        // No default model: every caller asks for the model the group's authorized ModelCard names.
        p.put("agentspaces.springai.model-client.enabled", "true");
        p.put("agentspaces.springai.memory.enabled", "true");
        p.put("agentspaces.springai.agent.serve[0].name", Desk.SERVING);
        p.put("agentspaces.springai.agent.serve[0].bean", "deskAgent");
        p.put("agentspaces.springai.agent.serve[0].description", "Answers a support case");
        p.put("agentspaces.springai.agent.serve[0].version", "1.0.0");
        p.put("agentspaces.springai.agent.serve[0].input", Ask.class.getName());
        p.put("agentspaces.springai.agent.serve[0].output", Answer.class.getName());
        p.put("agentspaces.springai.agent.serve[0].space", Desk.DESK);
        p.put("agentspaces.springai.agent.serve[0].lease", System.getProperty("interop.desk.lease", "PT2M"));
        // The desk writes its own turns as it makes them; SessionFeature would append them only when the run ends.
        p.put("agentspaces.springai.agent.serve[0].session", "none");
        // The same desk in four lines, served beside the graph; no checkpoints between its lines.
        p.put("agentspaces.springai.agent.serve[1].name", Desk.SIMPLE_SERVING);
        p.put("agentspaces.springai.agent.serve[1].bean", "simpleDeskAgent");
        p.put("agentspaces.springai.agent.serve[1].description", "Answers a support case, in four lines");
        p.put("agentspaces.springai.agent.serve[1].input", Ask.class.getName());
        p.put("agentspaces.springai.agent.serve[1].output", Answer.class.getName());
        p.put("agentspaces.springai.agent.serve[1].space", Desk.DESK);
        p.put("agentspaces.springai.agent.serve[1].lease", "PT2M");
        p.put("agentspaces.springai.agent.serve[1].session", "none");
        p.put("agentspaces.springai.agent.serve[1].checkpoint", "false");
        p.put("agentspaces.embabel.action-space", Desk.WORK);
        p.put("agentspaces.embabel.remote-action-timeout-millis", "120000");
        p.put("agentspaces.embabel.deploy-poll-millis", "250");
        return p;
    }

    /** Starts the first JVM's application. */
    public static ConfigurableApplicationContext start(int port, int seedPort) {
        return start(port, seedPort, Map.of());
    }

    /** Starts the first JVM's application with additional property overrides (for tests and multi-replica demos). */
    public static ConfigurableApplicationContext start(int port, int seedPort, Map<String, Object> overrides) {
        Map<String, Object> props = properties(port, seedPort);
        props.putAll(overrides);
        // Passed as a CLI arg so it takes precedence over Embabel's bundled default-llm property.
        return new SpringApplicationBuilder(SpringDeskApp.class).properties(props)
                .run("--embabel.models.default-llm=" + FLEET_LLM);
    }

    /**
     * Runs the first JVM: {@code SpringDesk <port> [seed port]}. It founds the group unless given a seed.
     */
    public static void main(String[] args) throws InterruptedException {
        int port = args.length > 0 ? Integer.parseInt(args[0]) : 7727;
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
