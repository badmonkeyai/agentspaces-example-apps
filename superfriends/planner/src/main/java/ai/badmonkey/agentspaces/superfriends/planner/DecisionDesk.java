package ai.badmonkey.agentspaces.superfriends.planner;

import static ai.badmonkey.agentspaces.api.space.Matchers.eq;

import ai.badmonkey.agentspaces.agent.Tagged;
import ai.badmonkey.agentspaces.agent.annotation.OnDecision;
import ai.badmonkey.agentspaces.agent.annotation.SpaceNotify;
import ai.badmonkey.agentspaces.agent.annotation.SpaceRef;
import ai.badmonkey.agentspaces.agent.capability.VoteClient;
import ai.badmonkey.agentspaces.api.space.Lease;
import ai.badmonkey.agentspaces.api.space.Space;
import ai.badmonkey.agentspaces.api.space.Template;
import ai.badmonkey.agentspaces.superfriends.wire.Fill;
import ai.badmonkey.agentspaces.api.space.SpaceEvent;
import ai.badmonkey.agentspaces.capabilities.vote.VoteCapability;
import ai.badmonkey.agentspaces.spring.SpaceAgent;
import ai.badmonkey.agentspaces.superfriends.common.Tags;
import ai.badmonkey.agentspaces.superfriends.wire.Approval;
import ai.badmonkey.agentspaces.superfriends.wire.DeskWindow;
import ai.badmonkey.agentspaces.superfriends.wire.Dossier;
import ai.badmonkey.agentspaces.superfriends.wire.ReportRequest;
import ai.badmonkey.agentspaces.superfriends.wire.Hall;
import ai.badmonkey.agentspaces.superfriends.wire.Inquiry;
import ai.badmonkey.agentspaces.superfriends.wire.Services;
import ai.badmonkey.agentspaces.superfriends.wire.TradeOrder;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.time.Duration;
import java.time.Instant;
import java.util.Objects;
import java.util.Optional;

/**
 * The decision (CONTRACT.md section 7 item 5 and section 9), as four reactions and nothing that
 * blocks or polls. The decision returns the approval when the operator is simulated, or waits for
 * a person's {@link Approval} under a leased {@link DeskWindow} when the operator is the console.
 * The approval returns the paper-trade order (once per decision) and opens a fill window. The
 * fill, or the lapse of either window, commissions the chart and the dossier, so the dossier
 * carries the position when there is one and is written without it rather than never. A hold
 * commissions them at once. The deck follows the dossier ({@link InquiryLedger}).
 */
@SpaceAgent(name = "decision-desk", description = "Turns the analysts' decision into a paper-trade order",
        goals = {"act on decisions"})
public class DecisionDesk {

    private static final Logger LOG = LoggerFactory.getLogger(DecisionDesk.class);

    /** The vote's lease ({@code @Propose lease = "30m"}): how long a console operator has to approve. */
    static final Duration APPROVAL_WINDOW = Duration.ofMinutes(30);
    static final String SIMULATED_OPERATOR = "simulated-operator";
    static final Lease ORDER_LEASE = Lease.of(Duration.ofHours(1));

    @SpaceRef(Hall.INQUIRIES)
    Space inquiries;
    @SpaceRef(Hall.ORDERS)
    Space orders;
    @SpaceRef(Hall.TASKS)
    Space tasks;
    @SpaceRef(Hall.REPORTS)
    Space reports;

    private final PlannerProperties properties;
    private final VoteClient votes;

    public DecisionDesk(PlannerProperties properties, VoteClient votes) {
        this.properties = Objects.requireNonNull(properties, "properties");
        this.votes = Objects.requireNonNull(votes, "votes");
    }

    /** Buy or sell: the approval, simulated here or awaited from the console; hold: the report phase at once. */
    @OnDecision(space = Hall.VOTES, prefix = Hall.POSITION_PREFIX, resultSpace = Hall.ORDERS, resultLease = "1h")
    public Tagged<Approval> decide(VoteCapability.Decision decision) {
        String id = decision.proposalId().substring(Hall.POSITION_PREFIX.length());
        String ticker = tickerOf(id, decision.proposalId());
        String winner = decision.winner();
        LOG.info("inquiry {} on {}: decided {} by {}", id, ticker, winner, decision.tally());
        if (!Hall.BUY.equals(winner) && !Hall.SELL.equals(winner)) {
            reportPhase(id, ticker);
            return null;
        }
        if (properties.consoleOperator()) {
            LOG.info("inquiry {}: awaiting the operator's approval for {}", id, APPROVAL_WINDOW);
            orders.write(new DeskWindow(id, ticker, decision.proposalId(), DeskWindow.APPROVAL, Instant.now()),
                    Lease.of(APPROVAL_WINDOW), Tags.of(id, ticker, Chair.SERVICE));
            return null;
        }
        return Tagged.of(new Approval(id, decision.proposalId(), SIMULATED_OPERATOR, Instant.now()),
                Tags.of(id, ticker, Chair.SERVICE));
    }

    /** An approval, whoever wrote it, becomes one order per decision and opens the fill window. */
    @SpaceNotify(space = Hall.ORDERS, resultLease = "1h", description = "Places the paper-trade order an approval allows")
    public Tagged<TradeOrder> order(Approval approval) {
        String id = approval.inquiryId();
        Optional<VoteCapability.Decision> decision = votes.decision(approval.decisionId());
        String winner = decision.map(VoteCapability.Decision::winner).orElse(Hall.HOLD);
        if (!Hall.BUY.equals(winner) && !Hall.SELL.equals(winner)) {
            LOG.warn("inquiry {}: approval by {} for a decision that is not a trade ({}); no order", id,
                    approval.approvedBy(), decision.isPresent() ? winner : "none");
            return null;
        }
        if (!orders.readAll(Template.of(TradeOrder.class).where("decisionId", eq(approval.decisionId())), 1).isEmpty()) {
            return null; // approved twice (the console and the simulation, or two operators): one order
        }
        String ticker = tickerOf(id, approval.decisionId());
        LOG.info("inquiry {}: approved by {}; ordering {} on {}", id, approval.approvedBy(), winner, ticker);
        orders.write(new DeskWindow(id, ticker, approval.decisionId(), DeskWindow.FILL, Instant.now()),
                Lease.of(properties.chair().fillWait()), Tags.of(id, ticker, Chair.SERVICE));
        return Tagged.of(new TradeOrder(id, ticker, winner, "shares", 100, approval.decisionId()),
                Tags.of(id, ticker, Chair.SERVICE));
    }

    /** The fill: the position is in the book, so the dossier can carry it. */
    @SpaceNotify(space = Hall.ORDERS, description = "Commissions the report phase once the order filled")
    public void filled(Fill fill) {
        LOG.info("inquiry {}: order filled by {} at {} (log #{})", fill.inquiryId(), fill.filledBy(), fill.price(),
                fill.logIndex());
        reportPhase(fill.inquiryId(), fill.ticker());
    }

    /** A window lapsed with no approval, or no fill: the report phase runs without the position. */
    @SpaceNotify(space = Hall.ORDERS, on = SpaceEvent.Kind.EXPIRED, description = "Commissions the report phase when a desk window lapses")
    public void lapsed(DeskWindow window) {
        if (DeskWindow.APPROVAL.equals(window.stage())
                && !orders.readAll(Template.of(Approval.class).where("inquiryId", eq(window.inquiryId())), 1).isEmpty()) {
            return; // approved in time: the order and its own window followed
        }
        LOG.warn("inquiry {}: no {} within the window; the dossier precedes the position", window.inquiryId(), window.stage());
        reportPhase(window.inquiryId(), window.ticker());
    }

    /** The ticker from the inquiry, else from the proposal's question, else empty. */
    private String tickerOf(String inquiryId, String proposalId) {
        Optional<String> fromInquiry = inquiries.read(Template.of(Inquiry.class).where("inquiryId", eq(inquiryId)))
                .map(Inquiry::ticker);
        if (fromInquiry.isPresent()) {
            return fromInquiry.get();
        }
        return votes.proposal(proposalId).map(VoteCapability.Proposal::question).map(DecisionDesk::tickerIn).orElse("");
    }

    static String tickerIn(String question) {
        for (String part : question.split(";")) {
            if (part.startsWith("ticker=")) {
                return part.substring("ticker=".length());
            }
        }
        return "";
    }

    /**
     * The chart and the dossier, once per inquiry; the deck follows the dossier. Left to the Embabel
     * seat when {@code superfriends.chair.report-phase} is false.
     */
    private void reportPhase(String id, String ticker) {
        if (!properties.chair().reportPhase()) {
            LOG.info("inquiry {}: report phase left to the planner (superfriends.chair.report-phase=false)", id);
            return;
        }
        if (!tasks.readAll(Template.of(ReportRequest.class).where("inquiryId", eq(id)), 1).isEmpty()
                || !reports.readAll(Template.of(Dossier.class).where("inquiryId", eq(id)), 1).isEmpty()) {
            return; // commissioned already (a fill after a lapsed window, or the reverse)
        }
        for (Services.Spec spec : Services.report()) {
            if (!"deck".equals(spec.name())) {
                tasks.write(spec.request(id, ticker), Chair.TASK_LEASE, Tags.of(id, ticker, spec.name()));
            }
        }
    }
}
