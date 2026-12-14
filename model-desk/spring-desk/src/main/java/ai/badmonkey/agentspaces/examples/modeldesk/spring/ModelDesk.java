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
import ai.badmonkey.agentspaces.examples.modeldesk.wire.Desk.CaseState;
import ai.badmonkey.agentspaces.examples.modeldesk.wire.Desk.Investigation;
import ai.badmonkey.agentspaces.examples.modeldesk.wire.Desk.LookupOrder;
import ai.badmonkey.agentspaces.examples.modeldesk.wire.Desk.OpenTicket;
import ai.badmonkey.agentspaces.examples.modeldesk.wire.Desk.IssueRefund;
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
import ai.badmonkey.agentspaces.examples.modeldesk.wire.Script;
import ai.badmonkey.agentspaces.springai.agent.FleetAgents;
import ai.badmonkey.agentspaces.springai.agent.GuardrailNodes;
import ai.badmonkey.agentspaces.springai.agent.RuleApproval;
import ai.badmonkey.agentspaces.springai.agent.RuleCheck;
import ai.badmonkey.agentspaces.springai.agent.RuleNodes;
import ai.badmonkey.agentspaces.springai.agent.Screened;
import ai.badmonkey.agentspaces.springai.guardrail.FleetGuardrails;
import org.springframework.ai.agent.Agent;
import org.springframework.ai.agent.ExecutionContext;
import org.springframework.ai.agent.ModelExecutionContext;
import org.springframework.ai.agent.SelectionPolicy;
import org.springframework.ai.agent.graph.ModelGraphAgent;
import org.springframework.ai.agent.graph.builtins.AgentNodes;
import org.springframework.ai.agent.graph.builtins.ToolCallLoop;
import org.springframework.ai.agent.serialization.SerializableStorage;
import org.springframework.ai.agent.tools.AgentTools;
import org.springframework.ai.chat.messages.UserMessage;
import org.springframework.ai.chat.model.ChatModel;
import org.springframework.ai.graph.Graph;
import org.springframework.ai.graph.Node;

import java.time.Duration;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * The model desk (PLAN.md, "The case"): one Spring AI {@link ModelGraphAgent} whose model, tools, reviewers, checkpoints,
 * approval rule and approver each live on another peer.
 *
 * <pre>
 * screen -&gt; intake -&gt; investigate (tool loop) -&gt; prepare -&gt; review (parallel, 2 of 3 in 30 s) -&gt; draft -&gt; check
 *   check: admitted -&gt; settle; needs approval -&gt; approve (interrupt) -&gt; settle; refused -&gt; refused reply
 *   settle (tool loop) -&gt; finish (structured reply)
 * </pre>
 */
public final class ModelDesk {

    static final SerializableStorage.Key<CaseState> CASE = SerializableStorage.Key.of("desk.case", CaseState.class);
    static final SerializableStorage.Key<Investigation> FACTS =
            SerializableStorage.Key.of("desk.facts", Investigation.class);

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
    @SuppressWarnings({"unchecked", "rawtypes"})
    public static Agent<Ask, Reply> desk(ChatModel chatModel, FleetAgents fleet, AgentSpaces.GroupContext group,
                                         FleetGuardrails guardrails) {
        Graph<Ask, Investigation> investigateLoop = ToolCallLoop.builder()
                .inputType(Ask.class, ask -> Script.prompt("INVESTIGATE", pairs("caseId", ask.caseId(), "order", ask.order())))
                .outputType(Investigation.class).build();
        Graph<SettleOrder, Settlement> settleLoop = ToolCallLoop.builder()
                .inputType(SettleOrder.class, s -> Script.prompt("SETTLE", pairs("caseId", s.caseId(), "order", s.order(),
                        "amount", s.amount(), "approval", s.approval(), "claim", s.claim())))
                .outputType(Settlement.class).build();

        Graph<Ask, Reply> graph = Graph.builder().inputType(Ask.class).outputType(Reply.class).build(g -> {
            // the customer's text, screened before any model sees it (moment 4a)
            Node<Ask, Screened<Ask>> screen = GuardrailNodes.screen("screen", Ask.class, guardrails, Ask::text);
            Node<Screened, Ask> intake = Node.builder("intake").inputType(Screened.class).outputType(Ask.class)
                    .action(ExecutionContext.class, (s, ctx) -> {
                        Ask ask = (Ask) s.input();
                        ctx.getStorage().set(CASE, new CaseState(ask.caseId(), ask.customer(), ask.order(), ask.text()));
                        return ask;
                    }).build();
            Node<Screened, Reply> screened = Node.builder("screened").inputType(Screened.class).outputType(Reply.class)
                    .action(s -> {
                        Ask ask = (Ask) s.input();
                        group.space(Desk.DESK).write(new ScreenRefused(ask.caseId(), s.check()), Lease.of(Duration.ofDays(1)));
                        return new Reply(ask.caseId(), "screened", "We could not take your request as written. Please"
                                + " describe the problem with your order.");
                    }).build();

            Node<Ask, Investigation> investigate = AgentNodes.subgraph("investigate", investigateLoop);
            Node<Investigation, ReviewAsk> prepare = Node.builder("prepare").inputType(Investigation.class)
                    .outputType(ReviewAsk.class).action(ExecutionContext.class, (inv, ctx) -> {
                        ctx.getStorage().set(FACTS, inv);
                        return new ReviewAsk(inv.caseId(), inv.order(), inv.paid(), ctx.getStorage().get(CASE).text());
                    }).build();

            // three reviewers on three peers, behind three models; the first two answers, within 30 s (moment 2): atLeast(2)
            // would wait out the window for the third
            Node<ReviewAsk, Verdict> review = AgentNodes.parallel("review", List.of(
                            AgentNodes.subAgent(Desk.REVIEW_SPRING, fleet.agent(Desk.REVIEW_SPRING, ReviewAsk.class, Review.class)),
                            AgentNodes.subAgent(Desk.REVIEW_LC4J, fleet.agent(Desk.REVIEW_LC4J, ReviewAsk.class, Review.class)),
                            AgentNodes.subAgent(Desk.REVIEW_SLOW, fleet.agent(Desk.REVIEW_SLOW, ReviewAsk.class, Review.class))),
                    SelectionPolicy.<Review>first(2).withTimeout(Duration.ofSeconds(30)),
                    ModelDesk::verdict,
                    Verdict.class);

            // the refund drafted from the order's facts, never from the model's text, and asked of the rule (moment 3)
            Node<Verdict, Refund> draft = Node.builder("draft").inputType(Verdict.class).outputType(Refund.class)
                    .action(ExecutionContext.class, (v, ctx) -> {
                        Investigation inv = ctx.getStorage().get(FACTS);
                        return new Refund(inv.caseId(), inv.order(), inv.paid(), "");
                    }).build();
            Node<Refund, RuleCheck<Refund>> check = RuleNodes.check("check", Refund.class, group, r -> r);
            Node<RuleCheck, RuleApproval> approve = (Node) AgentNodes.interrupt("approve", RuleCheck.class,
                    RuleApproval.class, rc -> rc);
            Node<RuleCheck, SettleOrder> admitted = Node.builder("admitted").inputType(RuleCheck.class)
                    .outputType(SettleOrder.class).action(ExecutionContext.class, (rc, ctx) -> settleOrder(ctx, ""))
                    .build();
            Node<RuleApproval, SettleOrder> approved = Node.builder("approved").inputType(RuleApproval.class)
                    .outputType(SettleOrder.class).action(ExecutionContext.class, (a, ctx) -> settleOrder(ctx, a.approvalId()))
                    .build();
            Node<RuleCheck, Reply> refused = Node.builder("refused").inputType(RuleCheck.class).outputType(Reply.class)
                    .action(ExecutionContext.class, (rc, ctx) -> new Reply(ctx.getStorage().get(CASE).caseId(), "refused",
                            "We could not refund this order: " + rc.decision().reason()))
                    .build();
            Node<RuleApproval, Reply> rejected = Node.builder("rejected").inputType(RuleApproval.class)
                    .outputType(Reply.class).action(ExecutionContext.class, (a, ctx) -> new Reply(
                            ctx.getStorage().get(CASE).caseId(), "rejected", "A colleague could not approve the refund: "
                            + a.reason()))
                    .build();

            Node<SettleOrder, Settlement> settle = AgentNodes.subgraph("settle", settleLoop);
            Node<Settlement, Reply> finish = Node.builder("finish").inputType(Settlement.class).outputType(Reply.class)
                    .action(ModelExecutionContext.class, (s, ctx) -> {
                        CaseState state = ctx.getStorage().get(CASE);
                        return ctx.callStructured(new UserMessage(Script.prompt("REPLY", pairs("caseId", s.caseId(),
                                "outcome", s.refunded() ? "refunded" : "refused", "amount", s.amount(), "order",
                                state.order(), "note", s.note()))), Reply.class).value();
                    }).build();

            g.edge(g.start, screen);
            g.edge(screen, intake, Screened::passed, s -> s);
            g.edge(screen, screened, s -> !s.passed(), s -> s);
            g.edge(intake, investigate);
            g.edge(investigate, prepare);
            g.edge(prepare, review);
            g.edge(review, draft);
            g.edge(draft, check);
            g.edge((Node) check, admitted, (java.util.function.Predicate<RuleCheck>) RuleCheck::admitted, rc -> rc);
            g.edge((Node) check, approve, (java.util.function.Predicate<RuleCheck>) RuleCheck::needsApproval, rc -> rc);
            g.edge((Node) check, refused, (java.util.function.Predicate<RuleCheck>) RuleCheck::refused, rc -> rc);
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
                        AgentTools.asToolCallback(fleet.agent(Desk.LOOKUP_ORDER, LookupOrder.class, OrderFacts.class)),
                        AgentTools.asToolCallback(fleet.agent(Desk.OPEN_TICKET, OpenTicket.class, Ticket.class)),
                        AgentTools.asToolCallback(fleet.agent(Desk.ISSUE_REFUND, IssueRefund.class, Refund.class)))
                .build();
    }

    private static SettleOrder settleOrder(ExecutionContext ctx, String approval) {
        Investigation inv = ctx.getStorage().get(FACTS);
        return new SettleOrder(inv.caseId(), inv.order(), inv.paid(), approval, ctx.getStorage().get(CASE).text());
    }

    private static Map<String, Object> pairs(Object... kv) {
        Map<String, Object> m = new LinkedHashMap<>();
        for (int i = 0; i + 1 < kv.length; i += 2) {
            m.put(String.valueOf(kv[i]), kv[i + 1]);
        }
        return m;
    }

    /**
     * The verdict of the reviews that came in. The selection keeps the branches' positions: a branch that had not
     * answered when the quorum was met is {@code null} in the list.
     */
    static Verdict verdict(List<Review> reviews) {
        List<Review> answered = reviews.stream().filter(java.util.Objects::nonNull).toList();
        return new Verdict(answered.get(0).caseId(), answered.stream().allMatch(Review::approve),
                answered.stream().map(Review::reviewer).toList());
    }
}
