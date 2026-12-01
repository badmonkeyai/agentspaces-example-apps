package ai.badmonkey.agentspaces.superfriends.planner.embabel;

import ai.badmonkey.agentspaces.agent.AgentSpaces;
import ai.badmonkey.agentspaces.agent.capability.VoteClient;
import ai.badmonkey.agentspaces.api.space.Lease;
import ai.badmonkey.agentspaces.api.space.Space;
import ai.badmonkey.agentspaces.capabilities.vote.VoteCapability;
import ai.badmonkey.agentspaces.superfriends.common.Assets;
import ai.badmonkey.agentspaces.superfriends.common.Recall;
import ai.badmonkey.agentspaces.superfriends.common.Scripted;
import ai.badmonkey.agentspaces.superfriends.common.Tags;
import ai.badmonkey.agentspaces.superfriends.wire.Dossier;
import ai.badmonkey.agentspaces.superfriends.wire.Hall;
import ai.badmonkey.agentspaces.superfriends.wire.Inquiry;
import ai.badmonkey.agentspaces.superfriends.wire.ReportRequest;
import com.embabel.agent.api.annotation.AchievesGoal;
import com.embabel.agent.api.annotation.Action;
import com.embabel.agent.api.annotation.Agent;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.chat.model.ChatModel;

import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;

/**
 * The local Embabel agent in the chair's seat (PLAN.md section 8). It knows how to open an inquiry,
 * wait for the analysts' decision, commission the dossier and brief the verdict; it cannot write a
 * dossier. The bridge's generated fleet agent carries that step ({@code report_ReportRequest}:
 * Claude's report service, a leased round trip through {@code tasks} into {@code reports}), and GOAP
 * finds {@code open -> awaitDecision -> commission -> report_ReportRequest -> brief}.
 *
 * <p>Writing the {@link Inquiry} wakes the hand-written {@code Chair} and with it the whole hall:
 * the gather services, the join, the motion, the ballots, the decision and the desk run exactly as
 * they do without Embabel. The seat only commissions the report itself, so {@code DecisionDesk}
 * runs with {@code superfriends.chair.report-phase=false}.
 */
@Agent(name = HallPlanner.NAME, description = "Opens an inquiry, waits for the hall's decision and briefs the verdict")
public class HallPlanner {

    private static final Logger LOG = LoggerFactory.getLogger(HallPlanner.class);
    public static final String NAME = "hall-planner";
    static final Lease INQUIRY_LEASE = Lease.of(Duration.ofHours(1));
    static final String OPENED_BY = "embabel";
    static final int EXCERPT_LINES = 12;
    /** How often {@link #awaitDecision} asks the vote capability for the decision. */
    static final Duration DECISION_POLL = Duration.ofMillis(250);

    /** What the planner is handed. */
    public record Question(String ticker, String question) {
    }

    /** The analysts' decision on the inquiry. */
    public record Decided(String inquiryId, String ticker, String winner, Map<String, Integer> tally) {
    }

    /** The planner's goal. */
    public record Verdict(String inquiryId, String ticker, String position, String summary) {
    }

    private final Space inquiries;
    private final Assets assets;
    private final VoteClient votes;
    private final ChatClient chat;
    private final EmbabelProperties settings;

    public HallPlanner(AgentSpaces.GroupContext group, Assets assets, VoteClient votes, ChatModel plannerChatModel,
                       EmbabelProperties settings) {
        this.inquiries = Objects.requireNonNull(group, "group").space(Hall.INQUIRIES);
        this.assets = Objects.requireNonNull(assets, "assets");
        this.votes = Objects.requireNonNull(votes, "votes");
        this.chat = ChatClient.create(Objects.requireNonNull(plannerChatModel, "plannerChatModel"));
        this.settings = Objects.requireNonNull(settings, "settings");
    }

    /** Recall first, then the inquiry: the write is what sets the hall in motion. */
    @Action(description = "Opens an inquiry on the hall about the ticker; the chair plans the gather phase")
    public Inquiry open(Question question) {
        String ticker = question.ticker().trim().toUpperCase(Locale.ROOT);
        String id = "INQ-" + Long.toString(System.currentTimeMillis(), 36).toUpperCase(Locale.ROOT);
        Duration maxAge = Duration.ofMinutes(settings.maxAgeMinutes());
        Set<String> fresh = Recall.freshServices(assets, ticker, maxAge, Instant.now());
        List<Map<String, String>> coverage = assets.coverage(ticker);
        LOG.info("inquiry {} on {}: recall says {} coverage rows, fresh within {}: {}", id, ticker, coverage.size(),
                maxAge, fresh);
        Inquiry inquiry = new Inquiry(id, ticker, question.question(), settings.maxAgeMinutes(), "", OPENED_BY,
                Instant.now());
        inquiries.write(inquiry, INQUIRY_LEASE, Tags.of(id, ticker, NAME));
        return inquiry;
    }

    /** A local wait, nothing leased: the analysts' decision closes the motion the hall put. */
    @Action(description = "Waits for the analysts' buy/sell/hold decision on the inquiry")
    public Decided awaitDecision(Inquiry inquiry) throws InterruptedException {
        String proposalId = Hall.positionProposal(inquiry.inquiryId());
        // The vote capability computes a decision from the proposal and its ballots; no Decision entry is
        // ever written to the votes space, so the wait asks the capability until quorum or the timeout.
        Instant deadline = Instant.now().plus(settings.decisionTimeout());
        Optional<VoteCapability.Decision> decision = votes.decision(proposalId);
        while (decision.isEmpty() && Instant.now().isBefore(deadline)) {
            Thread.sleep(DECISION_POLL.toMillis());
            decision = votes.decision(proposalId);
        }
        if (decision.isPresent()) {
            VoteCapability.Decision d = decision.get();
            LOG.info("inquiry {}: decided {} by {}", inquiry.inquiryId(), d.winner(), d.tally());
            return new Decided(inquiry.inquiryId(), inquiry.ticker(), d.winner(), d.tally());
        }
        throw new IllegalStateException("no decision on " + proposalId + " within " + settings.decisionTimeout());
    }

    @Action(description = "Commissions the research dossier on a decided inquiry")
    public ReportRequest commission(Decided decided) {
        return new ReportRequest(decided.inquiryId(), decided.ticker());
    }

    /** The goal: the position and a one-paragraph summary the model writes over the dossier. */
    @AchievesGoal(description = "A verdict on the question: the hall's position and a one-paragraph summary")
    @Action(description = "Briefs the verdict from the dossier and the decision")
    public Verdict brief(Dossier dossier) {
        String id = dossier.inquiryId();
        String position = votes.decision(Hall.positionProposal(id)).map(VoteCapability.Decision::winner).orElse(Hall.HOLD);
        String excerpt = excerpt(dossier.markdown());
        String summary;
        try {
            summary = chat.prompt().user(Scripted.marker("summarize", dossier.ticker())
                    + "Summarize this research dossier in one paragraph for a portfolio manager; the hall's position is "
                    + position + ".\n\n" + excerpt).call().content();
        } catch (RuntimeException e) {
            LOG.warn("inquiry {}: the model did not summarize ({}); using the dossier's first lines", id, e.toString());
            summary = excerpt;
        }
        if (summary == null || summary.isBlank()) {
            summary = excerpt;
        }
        return new Verdict(id, dossier.ticker(), position, summary.strip());
    }

    static String excerpt(String markdown) {
        if (markdown == null) {
            return "";
        }
        return String.join("\n", markdown.lines().limit(EXCERPT_LINES).toList());
    }
}
