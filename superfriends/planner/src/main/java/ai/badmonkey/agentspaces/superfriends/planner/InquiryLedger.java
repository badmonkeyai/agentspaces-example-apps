package ai.badmonkey.agentspaces.superfriends.planner;

import ai.badmonkey.agentspaces.agent.Tagged;
import ai.badmonkey.agentspaces.agent.annotation.SpaceNotify;
import ai.badmonkey.agentspaces.agent.capability.VoteClient;
import ai.badmonkey.agentspaces.capabilities.vote.VoteCapability;
import ai.badmonkey.agentspaces.spring.SpaceAgent;
import ai.badmonkey.agentspaces.superfriends.common.Tags;
import ai.badmonkey.agentspaces.superfriends.wire.Dossier;
import static ai.badmonkey.agentspaces.api.space.Matchers.eq;
import ai.badmonkey.agentspaces.superfriends.wire.Services;
import ai.badmonkey.agentspaces.superfriends.wire.DeckRequest;
import ai.badmonkey.agentspaces.api.space.Template;
import ai.badmonkey.agentspaces.api.space.Space;
import ai.badmonkey.agentspaces.agent.annotation.SpaceRef;
import ai.badmonkey.agentspaces.superfriends.wire.Hall;
import ai.badmonkey.agentspaces.superfriends.wire.InquiryClosed;

import java.time.Instant;
import java.util.Objects;
import java.util.Optional;

/**
 * The ledger line (CONTRACT.md section 7 item 7): the dossier closes the inquiry, {@code decided}
 * when the quorum chose a position, {@code held} otherwise.
 */
@SpaceAgent(name = "inquiry-ledger", description = "Closes every inquiry once its dossier is written",
        goals = {"keep the ledger"})
public class InquiryLedger {

    @SpaceRef(Hall.TASKS)
    Space tasks;

    private final VoteClient votes;
    private final PlannerProperties properties;

    public InquiryLedger(VoteClient votes, PlannerProperties properties) {
        this.votes = Objects.requireNonNull(votes, "votes");
        this.properties = Objects.requireNonNull(properties, "properties");
    }

    @SpaceNotify(space = Hall.REPORTS, resultLease = "30d", description = "Closes the inquiry behind a dossier")
    public Tagged<InquiryClosed> close(Dossier dossier) {
        String id = dossier.inquiryId();
        // The deck follows the dossier it is cut from (requested beside it, it rendered without one).
        if (properties.chair().reportPhase()
                && tasks.readAll(Template.of(DeckRequest.class).where("inquiryId", eq(id)), 1).isEmpty()) {
            Services.byName("deck").ifPresent(spec ->
                    tasks.write(spec.request(id, dossier.ticker()), Chair.TASK_LEASE, Tags.of(id, dossier.ticker(), spec.name())));
        }
        Optional<VoteCapability.Decision> decision = votes.decision(Hall.positionProposal(id));
        String winner = decision.map(VoteCapability.Decision::winner).orElse(Hall.HOLD);
        boolean decided = Hall.BUY.equals(winner) || Hall.SELL.equals(winner);
        String summary = (decision.isPresent()
                ? "position " + winner + " by " + decision.get().tally()
                : "no decision") + "; dossier by " + dossier.author() + " over " + dossier.findingIds().size()
                + " findings";
        return Tagged.of(new InquiryClosed(id, dossier.ticker(), decided ? "decided" : "held", summary, Instant.now()),
                Tags.of(id, dossier.ticker(), Chair.SERVICE));
    }
}
