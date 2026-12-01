package ai.badmonkey.agentspaces.superfriends.planner.console;

import static ai.badmonkey.agentspaces.api.space.Matchers.eq;

import ai.badmonkey.agentspaces.agent.AgentSpaces;
import ai.badmonkey.agentspaces.agent.capability.VoteClient;
import ai.badmonkey.agentspaces.api.space.Space;
import ai.badmonkey.agentspaces.api.space.Template;
import ai.badmonkey.agentspaces.capabilities.vote.VoteCapability;
import ai.badmonkey.agentspaces.console.ConsolePanel;
import ai.badmonkey.agentspaces.superfriends.wire.EvidenceExpected;
import ai.badmonkey.agentspaces.superfriends.wire.Finding;
import ai.badmonkey.agentspaces.superfriends.wire.Hall;
import ai.badmonkey.agentspaces.superfriends.wire.Inquiry;
import ai.badmonkey.agentspaces.superfriends.wire.InquiryClosed;
import ai.badmonkey.agentspaces.superfriends.wire.ServiceDone;
import ai.badmonkey.agentspaces.superfriends.wire.Thesis;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/** The "Hall" panel: one row per open inquiry and where it stands, read from the spaces. */
@Component
public class HallPanel implements ConsolePanel {

    private final Space inquiries;
    private final Space knowledge;
    private final Space reports;
    private final VoteClient votes;

    public HallPanel(AgentSpaces.GroupContext group, VoteClient votes) {
        this.inquiries = group.space(Hall.INQUIRIES);
        this.knowledge = group.space(Hall.KNOWLEDGE);
        this.reports = group.space(Hall.REPORTS);
        this.votes = votes;
    }

    @Override
    public String id() {
        return "hall";
    }

    @Override
    public String title() {
        return "Hall";
    }

    @Override
    public Object data() {
        List<Map<String, Object>> rows = new ArrayList<>();
        for (Inquiry inquiry : inquiries.readAll(Template.of(Inquiry.class), 100)) {
            String id = inquiry.inquiryId();
            Map<String, Object> row = new LinkedHashMap<>();
            row.put("inquiryId", id);
            row.put("ticker", inquiry.ticker());
            row.put("openedBy", inquiry.openedBy());
            row.put("question", inquiry.question());
            row.put("expected", knowledge.read(Template.of(EvidenceExpected.class).where("inquiryId", eq(id)))
                    .map(EvidenceExpected::services).orElse(0));
            row.put("done", knowledge.readAll(Template.of(ServiceDone.class).where("inquiryId", eq(id)), 100).size());
            row.put("findings", knowledge.readAll(Template.of(Finding.class).where("inquiryId", eq(id)), 500).size());
            row.put("theses", knowledge.readAll(Template.of(Thesis.class).where("inquiryId", eq(id)), 100).size());
            Optional<VoteCapability.Decision> decision = votes.decision(Hall.positionProposal(id));
            row.put("decision", decision.map(d -> d.winner() + " " + d.tally()).orElse("open"));
            row.put("closed", reports.read(Template.of(InquiryClosed.class).where("inquiryId", eq(id)))
                    .map(InquiryClosed::outcome).orElse(""));
            rows.add(row);
        }
        return rows;
    }
}
