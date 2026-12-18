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

package ai.badmonkey.agentspaces.examples.modeldesk.wire;

import java.util.List;
import java.util.Map;

/**
 * The model desk's names and records (docs/systems-engineering/demos/model-desk/PLAN.md). Every JVM uses these
 * classes: a space names an entry type by its class.
 */
public final class Desk {

    private Desk() {
    }

    // ---------------------------------------------------------------- the group
    public static final String GROUP = "model-desk";
    public static final String FOUNDING = "model-desk-v1";

    /** The served desk's asks and answers, the refund desk's asks and decisions. */
    public static final String DESK = "desk";
    /** The tools' inputs and results. */
    public static final String TOOLS = "tools";
    /**
     * The Spring reviewer's inputs and results. Each reviewer has its own space: a typed take is a worker pool that
     * claims every entry of its type in its space, so two different reviewers in one space would take each other's asks.
     */
    public static final String REVIEWS = "reviews";
    /** The LangChain4j reviewer's inputs and results. */
    public static final String REVIEWS_LC4J = "reviews-lc4j";
    /** The slow reviewer's inputs and results. */
    public static final String REVIEWS_SLOW = "reviews-slow";
    /** Model requests, chunks and responses. */
    public static final String MODELS = "model-requests";
    /** Spring AI Agent checkpoints and interrupts. */
    public static final String CHECKPOINTS = "checkpoints";
    /** One {@code ModelUsage} entry per model call, and the tools' {@link ToolRun} records. */
    public static final String USAGE = "usage";
    /** Rule books. */
    public static final String CONSTRAINTS = "constraints";

    /** Every space the desk's peers open. */
    public static final List<String> SPACES = List.of(DESK, TOOLS, REVIEWS, REVIEWS_LC4J, REVIEWS_SLOW, MODELS,
            CHECKPOINTS, CONSTRAINTS, USAGE);

    // ---------------------------------------------------------------- models, agents, rules
    public static final String DESK_MODEL = "desk-model";
    public static final String REVIEWER_A = "reviewer-a";
    public static final String REVIEWER_B = "reviewer-b";

    /** The served desk. */
    public static final String SERVING = "model-desk";
    /** The tools' card actions: the model calls them by these names. */
    public static final String LOOKUP_ORDER = "lookupOrder";
    public static final String OPEN_TICKET = "openTicket";
    public static final String ISSUE_REFUND = "issueRefund";
    /** The reviewers. */
    public static final String REVIEW_SPRING = "review-spring";
    public static final String REVIEW_LC4J = "reviewLc4j";
    public static final String REVIEW_SLOW = "reviewSlow";

    /** The refund rule's book, the desk's asset name, and the limit above which a person approves. */
    public static final String RULE_BOOK = "refunds";
    public static final String REFUND_DESK = "refund";
    public static final long APPROVAL_LIMIT = 100;
    /** The role whose holders approve refunds themselves, in a warranted group (srad/warrants-parity.md §7.3). */
    public static final String REFUND_ROLE = "refund-lead";

    // ---------------------------------------------------------------- ports (enterprise-platform/docs/PORTS.md)
    public static final int DESK_A_PORT = 7721;
    public static final int DESK_B_PORT = 7722;
    public static final int MODELS_SPRING_PORT = 7723;
    /** The seed: the one JVM never stopped. */
    public static final int MODELS_LC4J_PORT = 7724;
    /** The plain peers: the customer, the refund desk, the rules issuer, the slow reviewer and the killer. */
    public static final int PEERS_PORT = 7725;

    /** The orders the scripted shop knows, by id: what was paid. */
    public static final Map<String, Long> ORDERS = Map.of("B-220", 180L, "B-221", 80L, "B-222", 180L, "B-223", 60L);

    // ---------------------------------------------------------------- records
    /** A customer's case. */
    public record Ask(String caseId, String customer, String order, String text) {
    }

    public record LookupOrder(String caseId, String order) {
    }

    public record OrderFacts(String caseId, String order, long paid, String notes) {
    }

    public record OpenTicket(String caseId, String summary) {
    }

    public record Ticket(String caseId, String ticketId) {
    }

    /** What investigating the case found: the investigate loop's output, the ticket the model opened. */
    public record Investigation(String caseId, String ticketId) {
    }

    /** What a reviewer is asked: the order's facts and the customer's own words. */
    public record ReviewAsk(String caseId, String order, long paid, String claim) {
        /** The question each reviewer puts to its model. */
        public String prompt() {
            return "Review case %s: order %s, paid %d EUR. The customer wrote: \"%s\" Is a refund fair?"
                    .formatted(caseId, order, paid, claim.replace('\n', ' ').replace('"', '\''));
        }
    }

    public record Review(String caseId, String reviewer, boolean approve, String note) {
    }

    /** Two reviews combined. */
    public record Verdict(String caseId, boolean approve, List<String> reviewers) {
    }

    /** The refund tool's input: what the model asks to refund, with the approval it carries. */
    public record IssueRefund(String caseId, String order, long amount, String approval) {
    }

    /** A refund, written by the refund tool; the refund rule judges it (approval field, D9: judged at the write). */
    public record Refund(String caseId, String order, long amount, String approval) {
    }

    /** What the settle loop is asked to do. {@code claim} is the customer's text, which can try to fool the model. */
    public record SettleOrder(String caseId, String order, long amount, String approval, String claim) {
    }

    /**
     * One execution of a tool, written by the tools peer: the run and graph path of the call (from the call's
     * correlation tag) and its attempt.
     */
    public record ToolRun(String tool, String caseId, String run, String path, String attempt) {
    }

    /** A tool has started on a call: what the killer watches in {@code --kill-inside-tool}. */
    public record ToolStarted(String tool, String caseId, String run, String path, String attempt) {
    }

    /** What settling did: the settle loop's output. */
    public record Settlement(String caseId, long amount, boolean refunded, String note) {
    }

    /** The desk's answer to the customer. */
    public record Reply(String caseId, String outcome, String text) {
    }

    /** A case the guardrail stopped before any model saw it. */
    public record ScreenRefused(String caseId, String check) {
    }
}
