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
package ai.badmonkey.agentspaces.examples.rerank;

import ai.badmonkey.agentspaces.api.space.Lease;
import ai.badmonkey.agentspaces.api.space.Space;
import ai.badmonkey.agentspaces.api.space.SpaceEvent;
import ai.badmonkey.agentspaces.api.space.Subscription;
import ai.badmonkey.agentspaces.api.space.Template;
import ai.badmonkey.agentspaces.guardrail.GuardrailFinding;
import ai.badmonkey.agentspaces.guardrail.GuardrailPolicy;
import ai.badmonkey.agentspaces.langchain4j.LangChain4jFleet;
import ai.badmonkey.agentspaces.langchain4j.LangChain4jSettings;
import ai.badmonkey.agentspaces.langchain4j.scoring.FleetScoringModel;
import ai.badmonkey.agentspaces.langchain4j.scoring.ScoringOffer;
import ai.badmonkey.agentspaces.langchain4j.scoring.ScoringServer;
import ai.badmonkey.agentspaces.runtime.FleetRuntime;
import dev.langchain4j.data.segment.TextSegment;
import dev.langchain4j.model.chat.ChatModel;
import dev.langchain4j.model.decision.DecisionModel;
import dev.langchain4j.model.embedding.EmbeddingModel;
import dev.langchain4j.model.embedding.onnx.allminilml6v2.AllMiniLmL6V2EmbeddingModel;
import dev.langchain4j.model.google.genai.GoogleGenAiChatModel;
import dev.langchain4j.model.google.genai.GoogleGenAiDecisionModel;
import dev.langchain4j.model.output.Response;
import dev.langchain4j.model.scoring.DecisionScoringModel;
import dev.langchain4j.model.scoring.ScoringModel;
import dev.langchain4j.rag.DefaultRetrievalAugmentor;
import dev.langchain4j.rag.content.Content;
import dev.langchain4j.rag.content.ContentMetadata;
import dev.langchain4j.rag.content.aggregator.ContentAggregator;
import dev.langchain4j.rag.content.aggregator.ReRankingContentAggregator;
import dev.langchain4j.rag.content.retriever.ContentRetriever;
import dev.langchain4j.rag.content.retriever.EmbeddingStoreContentRetriever;
import dev.langchain4j.service.AiServices;
import dev.langchain4j.store.embedding.inmemory.InMemoryEmbeddingStore;

import java.time.Duration;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.atomic.AtomicReference;

import static ai.badmonkey.agentspaces.api.space.Matchers.eq;

/**
 * Three peers of one fleet over loopback TLS:
 * <ul>
 *   <li><b>gemini</b> is the only peer that holds the Gemini key. It serves
 *       {@code gemini-decision-1} as a scoring model (Guillaume Laforge's
 *       {@code DecisionScoringModel} over {@code GoogleGenAiDecisionModel}) and
 *       the Gemini chat model, both behind the fleet's guardrail policy where
 *       chunks are concerned.</li>
 *   <li><b>lexical</b> serves a keyless fallback scorer.</li>
 *   <li><b>desk</b> holds the handbook. It retrieves by embeddings, reranks
 *       through {@link FleetScoringModel} (Gemini first, lexical second), and
 *       answers through the fleet's chat model. It holds no key.</li>
 * </ul>
 * In production each peer is its own process on its own host; here they share
 * a JVM so one command runs the demo.
 */
public final class RerankFleet implements AutoCloseable {

    public static final String DECISION_MODEL = "gemini-decision-1";
    public static final String DEFAULT_CHAT_MODEL = "gemini-flash-lite-latest";

    /** How the gemini peer scores and answers: the live Gemini API, or the fixtures (no key). */
    public enum Mode { LIVE, FIXTURE }

    /** The desk's API: one question in, one answer out (LangChain4j AI Service). */
    public interface Concierge {
        String answer(String question);
    }

    /** One page's place in a ranking. */
    public record Ranked(String doc, double score) {
    }

    /** One question's trip through the pipeline, for the demo to print and the tests to check. */
    public record Turn(String question, List<Ranked> embedding, List<Ranked> reranked, List<String> kept,
                       List<String> scoredBy, List<String> fallbacks, String answer) {
    }

    private final Mode mode;
    private final String chatModelName;
    private final List<FleetRuntime> runtimes = new ArrayList<>();
    private final Space deskModels;
    private final ScoringServer geminiScorer;
    private final Concierge concierge;
    private final List<GuardrailFinding> findings = new CopyOnWriteArrayList<>();
    private final Subscription findingsFeed;
    private final AtomicReference<List<Content>> lastRetrieved = new AtomicReference<>(List.of());
    private final AtomicReference<List<Content>> lastKept = new AtomicReference<>(List.of());
    private final AtomicReference<List<Ranked>> lastScores = new AtomicReference<>(List.of());
    private final AtomicReference<Map<String, Object>> lastScoring = new AtomicReference<>(Map.of());

    private RerankFleet(Mode mode, String apiKey, String chatModelName, boolean guard) {
        this.mode = mode;
        this.chatModelName = chatModelName;
        List<Corpus.Page> pages = Corpus.load();

        // ---- gemini: the one peer with the key.
        int seed = Fleet.freePort();
        FleetRuntime gemini = start(seed, 0);
        LangChain4jFleet geminiFleet = LangChain4jFleet.builder(gemini)
                .modelServer(LangChain4jSettings.ModelServer.on()).build();
        DecisionModel decisionModel = mode == Mode.LIVE
                ? GoogleGenAiDecisionModel.builder()
                        .apiKey(apiKey)
                        .modelName(DECISION_MODEL)
                        .timeout(Duration.ofSeconds(20))   // the default is 20 minutes; shorten it on an interactive path
                        .maxRetries(1)
                        .build()
                : new FixtureDecisionModel(pages);
        ScoringModel decisionScorer = DecisionScoringModel.builder()
                .decisionModel(decisionModel)
                .maxSegmentsPerRequest(20)
                .build();
        this.geminiScorer = geminiFleet.scoringServer(Fleet.MODELS,
                Map.of(DECISION_MODEL, guarded(gemini, decisionScorer)), ScoringServer.Settings.defaults());
        // Two attempts of 45 s stay inside the desk's 120 s model-client timeout, so a slow or
        // overloaded provider comes back as the server's error rather than a client-side timeout.
        ChatModel chat = mode == Mode.LIVE
                ? GoogleGenAiChatModel.builder().apiKey(apiKey).modelName(chatModelName)
                        .temperature(0.0).timeout(Duration.ofSeconds(45)).maxRetries(1).build()
                : new FixtureChatModel();
        geminiFleet.modelServer(chatModelName, chat);

        // ---- lexical: a keyless fallback scorer.
        FleetRuntime lexical = start(Fleet.freePort(), seed);
        LangChain4jFleet.builder(lexical).build().scoringServer(Fleet.MODELS, LexicalScoringModel.NAME,
                guarded(lexical, new LexicalScoringModel()));

        // ---- desk: the handbook, the retriever, the reranker client, the AI Service. No key.
        FleetRuntime desk = start(Fleet.freePort(), seed);
        LangChain4jFleet deskFleet = LangChain4jFleet.builder(desk)
                .modelClient(LangChain4jSettings.ModelClient.of(chatModelName)).build();
        this.deskModels = deskFleet.fleet().requiredSpace(Fleet.MODELS, "models");
        if (guard) {
            deskFleet.fleet().requiredSpace(Fleet.POLICY, "policy")
                    .write(Policies.rerankPolicy(1), Lease.of(Duration.ofDays(1)));
        }
        this.findingsFeed = deskFleet.fleet().requiredSpace(Fleet.FINDINGS, "findings").notify(
                Template.of(GuardrailFinding.class), (SpaceEvent<GuardrailFinding> event) -> {
                    if (event.kind() == SpaceEvent.Kind.WRITTEN) {
                        findings.add(event.entry());
                    }
                }, Lease.of(Duration.ofDays(1)));

        EmbeddingModel embeddings = new AllMiniLmL6V2EmbeddingModel();
        InMemoryEmbeddingStore<TextSegment> store = new InMemoryEmbeddingStore<>();
        List<TextSegment> segments = pages.stream().map(Corpus.Page::segment).toList();
        store.addAll(embeddings.embedAll(segments).content(), segments);
        ContentRetriever retriever = EmbeddingStoreContentRetriever.builder()
                .embeddingStore(store).embeddingModel(embeddings)
                .maxResults(8).minScore(0.0)
                .build();

        FleetScoringModel fleetScorer = deskFleet.scoringModel(Fleet.MODELS, new FleetScoringModel.Settings(
                List.of(DECISION_MODEL, LexicalScoringModel.NAME), Duration.ofSeconds(30), 20));
        ContentAggregator reranker = ReRankingContentAggregator.builder()
                .scoringModel(recording(fleetScorer))
                .minScore(0.4)
                .maxResults(3)
                .build();

        this.concierge = AiServices.builder(Concierge.class)
                .chatModel(deskFleet.chatModel())
                .retrievalAugmentor(DefaultRetrievalAugmentor.builder()
                        .contentRetriever(query -> {
                            List<Content> found = retriever.retrieve(query);
                            lastRetrieved.set(found);
                            return found;
                        })
                        .contentAggregator(queries -> {
                            List<Content> kept = reranker.aggregate(queries);
                            lastKept.set(kept);
                            return kept;
                        })
                        .build())
                .build();
    }

    /** Starts the three peers and waits until both scorers' offers and the policy have reached the desk. */
    public static RerankFleet start(Mode mode, String apiKey, String chatModelName, boolean guard) {
        RerankFleet fleet = new RerankFleet(mode, apiKey, chatModelName, guard);
        fleet.awaitReady(Duration.ofSeconds(60), guard);
        return fleet;
    }

    public Mode mode() {
        return mode;
    }

    public String chatModelName() {
        return chatModelName;
    }

    /** Asks the desk one question and records what each stage did. */
    public Turn ask(String question) {
        lastRetrieved.set(List.of());
        lastKept.set(List.of());
        lastScores.set(List.of());
        lastScoring.set(Map.of());
        String answer = concierge.answer(question);
        List<Ranked> embedding = lastRetrieved.get().stream()
                .map(c -> new Ranked(doc(c), ((Number) c.metadata().getOrDefault(ContentMetadata.SCORE, 0.0))
                        .doubleValue()))
                .toList();
        List<String> kept = lastKept.get().stream().map(RerankFleet::doc).toList();
        @SuppressWarnings("unchecked")
        List<String> models = (List<String>) lastScoring.get().getOrDefault("models", List.of());
        @SuppressWarnings("unchecked")
        List<String> fallbacks = (List<String>) lastScoring.get().getOrDefault("fallbacks", List.of());
        return new Turn(question, embedding, lastScores.get(), kept, models, fallbacks, answer);
    }

    /** Takes Gemini's scorer off the fleet, as an outage or an exhausted quota would; the chat model stays. */
    public void stopGeminiScorer() {
        geminiScorer.stop();
        long deadline = System.nanoTime() + Duration.ofSeconds(30).toNanos();
        while (System.nanoTime() < deadline && offers(DECISION_MODEL) > 0) {
            pause();
        }
    }

    /** Every guardrail finding the scorers have written, as the desk peer saw them arrive. */
    public List<GuardrailFinding> findings() {
        return List.copyOf(findings);
    }

    @Override
    public void close() {
        findingsFeed.close();
        for (int i = runtimes.size() - 1; i >= 0; i--) {
            runtimes.get(i).close();
        }
    }

    // ---------------------------------------------------------------- internals

    private FleetRuntime start(int port, int seed) {
        FleetRuntime runtime = Fleet.start(port, seed);
        runtimes.add(runtime);
        return runtime;
    }

    private static ScoringModel guarded(FleetRuntime peer, ScoringModel scorer) {
        return new GuardedScoringModel(scorer, peer.context().requiredSpace(Fleet.POLICY, "policy"),
                peer.context().requiredSpace(Fleet.FINDINGS, "findings"));
    }

    /** Wraps the fleet scorer so the demo can show every candidate's score and who scored it. */
    private ScoringModel recording(FleetScoringModel scorer) {
        return (segments, query) -> {
            Response<List<Double>> response = scorer.scoreAll(segments, query);
            List<Ranked> ranked = new ArrayList<>();
            for (int i = 0; i < segments.size(); i++) {
                ranked.add(new Ranked(segments.get(i).metadata().getString("doc"), response.content().get(i)));
            }
            ranked.sort(Comparator.comparingDouble(Ranked::score).reversed());
            lastScores.set(List.copyOf(ranked));
            lastScoring.set(response.metadata());
            return response;
        };
    }

    private void awaitReady(Duration timeout, boolean guard) {
        long deadline = System.nanoTime() + timeout.toNanos();
        while (System.nanoTime() < deadline) {
            boolean policy = !guard || policyVisibleEverywhere();
            if (offers(DECISION_MODEL) > 0 && offers(LexicalScoringModel.NAME) > 0 && policy) {
                return;
            }
            pause();
        }
        throw new IllegalStateException("the fleet did not come up within " + timeout);
    }

    private boolean policyVisibleEverywhere() {
        for (FleetRuntime runtime : runtimes) {
            Space policies = runtime.context().requiredSpace(Fleet.POLICY, "policy");
            if (policies.readAll(Template.of(GuardrailPolicy.class), 4).isEmpty()) {
                return false;
            }
        }
        return true;
    }

    private int offers(String model) {
        return deskModels.readAll(Template.of(ScoringOffer.class).where("model", eq(model)), 8).size();
    }

    private static String doc(Content content) {
        return content.textSegment().metadata().getString("doc");
    }

    private static void pause() {
        try {
            Thread.sleep(100);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException("interrupted", e);
        }
    }
}
