package ai.badmonkey.agentspaces.superfriends.planner.console;

import ai.badmonkey.agentspaces.agent.AgentSpaces;
import ai.badmonkey.agentspaces.api.space.EntryHandle;
import ai.badmonkey.agentspaces.api.space.Lease;
import ai.badmonkey.agentspaces.api.space.Space;
import ai.badmonkey.agentspaces.console.CommandContext;
import ai.badmonkey.agentspaces.console.ConsoleCommand;
import ai.badmonkey.agentspaces.superfriends.common.Tags;
import ai.badmonkey.agentspaces.superfriends.wire.Hall;
import ai.badmonkey.agentspaces.superfriends.wire.Inquiry;
import org.springframework.stereotype.Component;

import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/** "Open inquiry": a person's entry point. Writes an {@link Inquiry} the chair picks up like any other. */
@Component
public class OpenInquiryCommand implements ConsoleCommand {

    public static final String ID = "open-inquiry";
    static final int DEFAULT_MAX_AGE_MINUTES = 360;
    static final String OPENED_BY = "console";

    private final Space inquiries;

    public OpenInquiryCommand(AgentSpaces.GroupContext group) {
        this.inquiries = group.space(Hall.INQUIRIES);
    }

    @Override
    public String id() {
        return ID;
    }

    @Override
    public String title() {
        return "Open inquiry";
    }

    @Override
    public String description() {
        return "Asks the hall a question about a ticker; the chair plans the services, the analysts vote.";
    }

    @Override
    public List<Field> fields() {
        return List.of(Field.text("ticker", "Ticker"), Field.text("question", "Question"));
    }

    @Override
    public Outcome execute(Map<String, String> args, CommandContext ctx) {
        String ticker = args.getOrDefault("ticker", "").trim().toUpperCase(Locale.ROOT);
        String question = args.getOrDefault("question", "").trim();
        if (ticker.isEmpty()) {
            return Outcome.failed("an inquiry needs a ticker");
        }
        String id = "INQ-" + Long.toString(System.currentTimeMillis(), 36).toUpperCase(Locale.ROOT);
        Inquiry inquiry = new Inquiry(id, ticker, question, DEFAULT_MAX_AGE_MINUTES, "", OPENED_BY, Instant.now());
        EntryHandle handle = inquiries.write(inquiry, Lease.of(Duration.ofHours(1)), Tags.of(id, ticker, OPENED_BY));
        ctx.audit(ID, ctx.operator() + " opened " + id + " on " + ticker + ": " + question);
        return Outcome.dispatched("opened " + id + " on " + ticker, handle.entryId().value());
    }
}
