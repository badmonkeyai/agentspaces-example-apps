package ai.badmonkey.agentspaces.superfriends.planner.console;

import static ai.badmonkey.agentspaces.api.space.Matchers.eq;

import ai.badmonkey.agentspaces.agent.AgentSpaces;
import ai.badmonkey.agentspaces.api.space.EntryHandle;
import ai.badmonkey.agentspaces.api.space.Lease;
import ai.badmonkey.agentspaces.api.space.Space;
import ai.badmonkey.agentspaces.api.space.Template;
import ai.badmonkey.agentspaces.console.CommandContext;
import ai.badmonkey.agentspaces.console.ConsoleCommand;
import ai.badmonkey.agentspaces.superfriends.common.Tags;
import ai.badmonkey.agentspaces.superfriends.wire.Approval;
import ai.badmonkey.agentspaces.superfriends.wire.Hall;
import ai.badmonkey.agentspaces.superfriends.wire.Inquiry;
import org.springframework.stereotype.Component;

import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Map;

/**
 * "Approve": the human gate. With {@code SUPERFRIENDS_OPERATOR=console} the decision handler waits
 * for this {@link Approval} in {@code orders} before it places the trade order.
 */
@Component
public class ApproveCommand implements ConsoleCommand {

    public static final String ID = "approve";

    private final Space orders;
    private final Space inquiries;

    public ApproveCommand(AgentSpaces.GroupContext group) {
        this.orders = group.space(Hall.ORDERS);
        this.inquiries = group.space(Hall.INQUIRIES);
    }

    @Override
    public String id() {
        return ID;
    }

    @Override
    public String title() {
        return "Approve decision";
    }

    @Override
    public String description() {
        return "Approves the analysts' decision on an inquiry so the desk may execute the order.";
    }

    @Override
    public List<Field> fields() {
        return List.of(Field.text("inquiryId", "Inquiry id"));
    }

    @Override
    public Outcome execute(Map<String, String> args, CommandContext ctx) {
        String id = args.getOrDefault("inquiryId", "").trim();
        if (id.isEmpty()) {
            return Outcome.failed("name the inquiry to approve");
        }
        String ticker = inquiries.read(Template.of(Inquiry.class).where("inquiryId", eq(id)))
                .map(Inquiry::ticker).orElse("");
        Approval approval = new Approval(id, Hall.positionProposal(id), ctx.operator(), Instant.now());
        EntryHandle handle = orders.write(approval, Lease.of(Duration.ofHours(1)), Tags.of(id, ticker, "console"));
        ctx.audit(ID, ctx.operator() + " approved " + id);
        return Outcome.dispatched("approved " + id + " as " + ctx.operator(), handle.entryId().value());
    }
}
