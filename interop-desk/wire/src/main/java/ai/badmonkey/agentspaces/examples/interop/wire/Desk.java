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
package ai.badmonkey.agentspaces.examples.interop.wire;

import java.util.Map;

/**
 * The interop desk's records and names (README.md). Every record carries the case id, so a result is tied to its case.
 */
public final class Desk {

    private Desk() {
    }

    /** The group's founding text: both JVMs join the group it founds. */
    public static final String FOUNDING = "interop-desk-v1";
    /** The group's name in configuration. */
    public static final String GROUP = "interop-desk";
    /** Where cases arrive and answers go: the desk's space. */
    public static final String DESK = "desk";
    /** Where addressed Embabel actions run (TopicClassifier). */
    public static final String WORK = "work";
    /** Dedicated space for the LangChain4j specialist plain take (docs/agents.md). */
    public static final String SPECIALIST = "specialist";
    /** Dedicated space for the Clojure guardrail plain take (docs/agents.md). */
    public static final String GUARDRAIL = "guardrail";
    /** The fleet model service. */
    public static final String MODELS = "model-requests";
    /** The shared session log. */
    public static final String CONVERSATIONS = "conversations";
    /** Where the topic cloud is kept. */
    public static final String TOPICS = "topics";
    /** The checkpoints of the desk's runs. */
    public static final String CHECKPOINTS = "checkpoints";
    /** The model the scripted model server serves. */
    public static final String MODEL = "desk-model";
    /** The served agent's name. */
    public static final String SERVING = "interop-desk";
    /** The same desk in four lines, served beside the graph desk. */
    public static final String SIMPLE_SERVING = "interop-desk-simple";

    /** The session a case's conversation is kept under. */
    public static String session(String caseId) {
        return "case-" + caseId;
    }

    /** A customer's question: the desk's input. */
    public record Ask(String caseId, String customer, String text) {
    }

    /** What the Embabel classifier is asked to classify. */
    public record Classify(String caseId, String text) {
    }

    /** The case's topic, as the Embabel classifier names it. */
    public record Topic(String caseId, String topic) {
    }

    /** What the desk asks the LangChain4j specialist: continue the case's conversation with this question. */
    public record Consult(String caseId, String session, String question) {
    }

    /** The specialist's turn. */
    public record Advice(String caseId, String text) {
    }

    /**
     * A draft answer the Clojure guardrail screens.
     *
     * @param caseId        the case identifier
     * @param session       the conversation session in {@value #CONVERSATIONS}
     * @param text          the draft text to screen
     * @param expectedTurns minimum turns expected in the session log before screening (0 = do not wait)
     */
    public record Draft(String caseId, String session, String text, int expectedTurns) {
        /** Convenience constructor with no replication wait. */
        public Draft(String caseId, String session, String text) {
            this(caseId, session, text, 0);
        }
    }

    /** The guardrail's verdict: the text to send, what it did ({@code pass}, {@code redact} or {@code refuse}), and why. */
    public record Verdict(String caseId, String text, String action, String note) {
    }

    /** The desk's answer to the customer. */
    public record Answer(String caseId, String topic, String text, String verdict) {
    }

    /** The topic cloud the Groovy counter keeps: the words used most across every conversation in the log. */
    public record TopicCloud(Map<String, Integer> words, int conversations, long updatedMillis) {
    }
}
