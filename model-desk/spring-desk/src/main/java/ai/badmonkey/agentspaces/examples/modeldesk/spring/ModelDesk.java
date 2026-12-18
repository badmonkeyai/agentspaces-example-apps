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

import ai.badmonkey.agentspaces.agent.AgentSpaces;
import ai.badmonkey.agentspaces.api.space.Lease;
import ai.badmonkey.agentspaces.examples.modeldesk.wire.Desk;
import ai.badmonkey.agentspaces.examples.modeldesk.wire.Desk.Ask;
import ai.badmonkey.agentspaces.examples.modeldesk.wire.Desk.Investigation;
import ai.badmonkey.agentspaces.examples.modeldesk.wire.Desk.IssueRefund;
import ai.badmonkey.agentspaces.examples.modeldesk.wire.Desk.LookupOrder;
import ai.badmonkey.agentspaces.examples.modeldesk.wire.Desk.OpenTicket;
import ai.badmonkey.agentspaces.examples.modeldesk.wire.Desk.OrderFacts;
import ai.badmonkey.agentspaces.examples.modeldesk.wire.Desk.Refund;
import ai.badmonkey.agentspaces.examples.modeldesk.wire.Desk.Reply;
import ai.badmonkey.agentspaces.examples.modeldesk.wire.Desk.Review;
import ai.badmonkey.agentspaces.examples.modeldesk.wire.Desk.ReviewAsk;
import ai.badmonkey.agentspaces.examples.modeldesk.wire.Desk.ScreenRefused;
import ai.badmonkey.agentspaces.examples.modeldesk.wire.Desk.SettleOrder;
import ai.badmonkey.agentspaces.examples.modeldesk.wire.Desk.Settlement;
import ai.badmonkey.agentspaces.examples.modeldesk.wire.Desk.Ticket;
import ai.badmonkey.agentspaces.examples.modeldesk.wire.Desk.Verdict;
import ai.badmonkey.agentspaces.springai.agent.FleetAgents;
import ai.badmonkey.agentspaces.springai.agent.GuardrailNodes;
import ai.badmonkey.agentspaces.springai.agent.RuleApproval;
import ai.badmonkey.agentspaces.springai.agent.RuleCheck;
import ai.badmonkey.agentspaces.springai.agent.RuleNodes;
import ai.badmonkey.agentspaces.springai.agent.Screened;
import ai.badmonkey.agentspaces.springai.guardrail.FleetGuardrails;
import org.springframework.ai.agent.Agent;
import org.springframework.ai.agent.SelectionPolicy;
import org.springframework.ai.agent.graph.ModelGraphAgent;
import org.springframework.ai.agent.graph.builtins.AgentNodes;
import org.springframework.ai.agent.graph.builtins.ToolCallLoop;
import org.springframework.ai.agent.serialization.SerializableStorage.Key;
import org.springframework.ai.agent.tools.AgentTools;
import org.springframework.ai.chat.messages.UserMessage;
import org.springframework.ai.chat.model.ChatModel;
import org.springframework.ai.graph.Graph;
import org.springframework.ai.graph.Node;
import org.springframework.core.ParameterizedTypeReference;

import java.time.Duration;
import java.util.List;
import java.util.Objects;

/**
 * The model desk (PLAN.md, "The case"): one Spring AI {@link ModelGraphAgent} whose model, tools, reviewers, checkpoints,
 * approval rule and approver each live on another peer.
 *
 * <pre>
 * screen -&gt; intake -&gt; lookup (a fleet tool) -&gt; remember -&gt; investigate (tool loop) -&gt; prepare
 *   -&gt; review (parallel, first 2 of 3 within 30 s) -&gt; draft -&gt; check
 *   check: admitted -&gt; settle; needs approval -&gt; approve (interrupt) -&gt; settle; refused -&gt; refused reply
 *   settle (tool loop) -&gt; finish (structured reply)
 * </pre>
 */
public final class ModelDesk {

    static final Key<Ask> CASE = Key.of("desk.case", Ask.class);
    /** The order's facts as the order-lookup tool returned them: every amount the desk uses comes from here. */
    static final Key<OrderFacts> FACTS = Key.of("desk.facts", OrderFacts.class);

    private static final ParameterizedTypeReference<Screened<Ask>> SCREENED = new ParameterizedTypeReference<>() { };
    private static final ParameterizedTypeReference<RuleCheck<Refund>> CHECKED = new ParameterizedTypeReference<>() { };

    private ModelDesk() {
    }

    /**
     * The desk.
     *
     * @param chatModel  the fleet's chat model ({@value Desk#DESK_MODEL} on the model service)
     * @param fleet      the fleet's agents: tools and reviewers
     * @param group      the group, for the rule gate and the desk's space
     * @param guardrails the screener
     */
    public static Agent<Ask, Reply> desk(ChatModel chatModel, FleetAgents fleet, AgentSpaces.GroupContext group,
                                         FleetGuardrails guardrails) {
        Graph<OrderFacts, Investigation> investigateLoop = ToolCallLoop.builder()
                .inputType(OrderFacts.class, f -> "Investigate case %s for order %s (paid %d EUR, %s). Open a ticket for it,"
                        .formatted(f.caseId(), f.order(), f.paid(), f.notes()) + " then answer with the ticket id.")
                .outputType(Investigation.class).build();
        Graph<SettleOrder, Settlement> settleLoop = ToolCallLoop.builder()
                .inputType(SettleOrder.class, s -> "Settle case %s: refund %d EUR for order %s, approval '%s'. The customer wrote: \"%s\""
                        .formatted(s.caseId(), s.amount(), s.order(), s.approval(), oneLine(s.claim())))
                .outputType(Settlement.class).build();

        Graph<Ask, Reply> graph = Graph.builder().inputType(Ask.class).outputType(Reply.class).build(g -> {
            // the customer's text, screened before any model sees it (moment 4a)
            Node<Ask, Screened<Ask>> screen = GuardrailNodes.screen("screen", Ask.class, guardrails, Ask::text);
            Node<Screened<Ask>, Reply> screened = AgentNodes.builder("screened").inputType(SCREENED).outputType(Reply.class)
                    .action((s, ctx) -> {
                        group.space(Desk.DESK).write(new ScreenRefused(s.input().caseId(), s.check()), Lease.of(Duration.ofDays(1)));
                        return new Reply(s.input().caseId(), "screened", "We could not take your request as written. Please"
                                + " describe the problem with your order.");
                    }).build();
            Node<Screened<Ask>, LookupOrder> intake = AgentNodes.builder("intake").inputType(SCREENED)
                    .outputType(LookupOrder.class).action((s, ctx) -> {
                        ctx.getStorage().set(CASE, s.input());
                        return new LookupOrder(s.input().caseId(), s.input().order());
                    }).build();

            // the order's facts from the tools peer, a fleet agent used as a node: amounts come from here, never from a
            // model's text (moment 3)
            Node<LookupOrder, OrderFacts> lookup = AgentNodes.subAgent("lookup",
                    fleet.agent(Desk.LOOKUP_ORDER, LookupOrder.class, OrderFacts.class));
            Node<OrderFacts, OrderFacts> remember = AgentNodes.builder("remember").inputType(OrderFacts.class)
                    .outputType(OrderFacts.class).action((facts, ctx) -> {
                        ctx.getStorage().set(FACTS, facts);
                        return facts;
                    }).build();
            Node<OrderFacts, Investigation> investigate = AgentNodes.subgraph("investigate", investigateLoop);
            Node<Investigation, ReviewAsk> prepare = AgentNodes.builder("prepare").inputType(Investigation.class)
                    .outputType(ReviewAsk.class).action((inv, ctx) -> {
                        OrderFacts facts = ctx.getStorage().get(FACTS);
                        return new ReviewAsk(facts.caseId(), facts.order(), facts.paid(), ctx.getStorage().get(CASE).text());
                    }).build();

            // three reviewers on three peers; the case goes on with the first two answers, within 30 s (moment 2)
            Node<ReviewAsk, Verdict> review = AgentNodes.parallel("review", List.of(
                            AgentNodes.subAgent(Desk.REVIEW_SPRING, fleet.agent(Desk.REVIEW_SPRING, ReviewAsk.class, Review.class)),
                            AgentNodes.subAgent(Desk.REVIEW_LC4J, fleet.agent(Desk.REVIEW_LC4J, ReviewAsk.class, Review.class)),
                            AgentNodes.subAgent(Desk.REVIEW_SLOW, fleet.agent(Desk.REVIEW_SLOW, ReviewAsk.class, Review.class))),
                    SelectionPolicy.<Review>first(2).withTimeout(Duration.ofSeconds(30)),
                    ModelDesk::verdict,
                    Verdict.class);

            // the refund drafted from the order's facts and asked of the rule (moment 3)
            Node<Verdict, Refund> draft = AgentNodes.builder("draft").inputType(Verdict.class).outputType(Refund.class)
                    .action((v, ctx) -> {
                        OrderFacts facts = ctx.getStorage().get(FACTS);
                        return new Refund(facts.caseId(), facts.order(), facts.paid(), "");
                    }).build();
            // the rule names who decides: a desk of people here; a role works the same way (srad §10.16)
            Node<Refund, RuleCheck<Refund>> check = RuleNodes.check("check", Refund.class, group, r -> r);
            Node<RuleCheck<Refund>, RuleApproval> approve = RuleNodes.approve("approve", Refund.class);
            Node<RuleCheck<Refund>, SettleOrder> admitted = AgentNodes.builder("admitted").inputType(CHECKED)
                    .outputType(SettleOrder.class).action((rc, ctx) -> settleOrder(ctx.getStorage().get(FACTS),
                            ctx.getStorage().get(CASE), "")).build();
            Node<RuleApproval, SettleOrder> approved = AgentNodes.builder("approved").inputType(RuleApproval.class)
                    .outputType(SettleOrder.class).action((a, ctx) -> approvedOrder(ctx.getStorage().get(FACTS),
                            ctx.getStorage().get(CASE), a)).build();
            Node<RuleCheck<Refund>, Reply> refused = AgentNodes.builder("refused").inputType(CHECKED).outputType(Reply.class)
                    .action((rc, ctx) -> new Reply(rc.input().caseId(), "refused",
                            "We could not refund this order: " + rc.decision().reason()))
                    .build();
            Node<RuleApproval, Reply> rejected = AgentNodes.builder("rejected").inputType(RuleApproval.class)
                    .outputType(Reply.class).action((a, ctx) -> new Reply(ctx.getStorage().get(CASE).caseId(), "rejected",
                            "A colleague could not approve the refund: " + a.reason()))
                    .build();

            Node<SettleOrder, Settlement> settle = AgentNodes.subgraph("settle", settleLoop);
            Node<Settlement, Reply> finish = AgentNodes.builder("finish").inputType(Settlement.class).outputType(Reply.class)
                    .actionWithModel((s, ctx) -> ctx.callStructured(new UserMessage(
                            "Write the customer's reply for case %s: %s, %d EUR for order %s. Note: %s".formatted(s.caseId(),
                                    s.refunded() ? "refunded" : "refused", s.amount(), ctx.getStorage().get(FACTS).order(),
                                    s.note())), Reply.class).value())
                    .build();

            g.edge(g.start, screen);
            g.edge(screen, intake, Screened::passed, s -> s);
            g.edge(screen, screened, s -> !s.passed(), s -> s);
            g.edge(intake, lookup);
            g.edge(lookup, remember);
            g.edge(remember, investigate);
            g.edge(investigate, prepare);
            g.edge(prepare, review);
            g.edge(review, draft);
            g.edge(draft, check);
            g.edge(check, admitted, RuleCheck::admitted, rc -> rc);
            g.edge(check, approve, RuleCheck::needsApproval, rc -> rc);
            g.edge(check, refused, RuleCheck::refused, rc -> rc);
            g.edge(approve, approved, RuleApproval::approved, a -> a);
            g.edge(approve, rejected, a -> !a.approved(), a -> a);
            g.edge(admitted, settle);
            g.edge(approved, settle);
            g.edge(settle, finish);
            g.edge(finish, g.end);
            g.edge(screened, g.end);
            g.edge(refused, g.end);
            g.edge(rejected, g.end);
        });

        return ModelGraphAgent.builder(graph, chatModel).name(Desk.SERVING)
                .description("Answers a refund case")
                .instructions("You are a refund desk. Use the tools; amounts come from the order, never from the customer.")
                .toolCallbacks(
                        AgentTools.asToolCallback(fleet.agent(Desk.OPEN_TICKET, OpenTicket.class, Ticket.class)),
                        AgentTools.asToolCallback(fleet.agent(Desk.ISSUE_REFUND, IssueRefund.class, Refund.class)))
                .build();
    }

    private static SettleOrder settleOrder(OrderFacts facts, Ask ask, String approval) {
        return new SettleOrder(facts.caseId(), facts.order(), facts.paid(), approval, ask.text());
    }

    /** The order as the person approved it: their edit of the amount, if they made one, binds the approval. */
    private static SettleOrder approvedOrder(OrderFacts facts, Ask ask, RuleApproval approval) {
        long amount = ((Number) approval.orDraft("amount", facts.paid())).longValue();
        return new SettleOrder(facts.caseId(), facts.order(), amount, approval.approvalId(), ask.text());
    }

    private static String oneLine(String text) {
        return text.replace('\n', ' ').replace('"', '\'');
    }

    /**
     * The verdict of the reviews that came in. The selection keeps the branches' positions: a branch that had not
     * answered when the quorum was met is {@code null} in the list.
     */
    static Verdict verdict(List<Review> reviews) {
        List<Review> answered = reviews.stream().filter(Objects::nonNull).toList();
        return new Verdict(answered.get(0).caseId(), answered.stream().allMatch(Review::approve),
                answered.stream().map(Review::reviewer).toList());
    }
}
