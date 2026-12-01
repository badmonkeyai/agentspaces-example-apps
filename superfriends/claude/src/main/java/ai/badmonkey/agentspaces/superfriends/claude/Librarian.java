package ai.badmonkey.agentspaces.superfriends.claude;

import ai.badmonkey.agentspaces.api.space.Lease;
import ai.badmonkey.agentspaces.content.Content;
import ai.badmonkey.agentspaces.api.space.Space;
import ai.badmonkey.agentspaces.micronaut.FleetContext;
import ai.badmonkey.agentspaces.superfriends.common.Assets;
import ai.badmonkey.agentspaces.superfriends.common.Leases;
import ai.badmonkey.agentspaces.superfriends.common.Recall;
import ai.badmonkey.agentspaces.superfriends.common.Scripted;
import ai.badmonkey.agentspaces.superfriends.common.Swarm;
import ai.badmonkey.agentspaces.superfriends.common.Tags;
import ai.badmonkey.agentspaces.superfriends.wire.Hall;
import dev.langchain4j.model.chat.ChatModel;
import io.micronaut.context.annotation.Requires;
import jakarta.inject.Singleton;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.Map;
import java.util.Optional;

/**
 * What every service on this peer shares: the peer's own model, the "ask the graph first"
 * context from the two assets, and the hall's write conventions (tags on every record, the
 * lease discipline of CONTRACT.md section 4). The model is the peer's own ChatModel bean: the
 * scripted one at level 0, Anthropic's with a key; the fleet client is secondary and never
 * chosen for the services' own calls.
 */
@Singleton
@Requires(property = "agentspaces.enabled", notEquals = "false")
public class Librarian {

    private static final Logger LOG = LoggerFactory.getLogger(Librarian.class);

    public static final String PEER = "claude";

    private final FleetContext fleet;
    private final ChatModel model;
    private final Assets assets;

    public Librarian(FleetContext fleet, ChatModel model) {
        this.fleet = fleet;
        this.model = model;
        this.assets = new Assets(fleet.group().space(Hall.DATA), fleet.group().discovery(), PEER);
    }

    public FleetContext fleet() {
        return fleet;
    }

    public Assets assets() {
        return assets;
    }

    public Space space(String name) {
        return fleet.group().space(name);
    }

    /** The group's content swarm (agentspaces.content.enabled). */
    public Optional<Content> swarm() {
        return Swarm.of(fleet.group());
    }

    /** Publishes an inquiry product to the swarm and announces it in {@code reports}. */
    public void publish(String inquiryId, String ticker, String kind, String name, String mediaType, String text) {
        Swarm.announce(fleet.group(), inquiryId, ticker, kind, name, mediaType,
                text.getBytes(java.nio.charset.StandardCharsets.UTF_8), PEER)
                .ifPresent(a -> LOG.info("{} {}: {} in the swarm as {} ({} pieces)", kind, inquiryId, name, a.root(), a.pieces()));
    }

    /** One model call: the task marker first, then what the fleet already knows, then the prompt. */
    public String ask(String task, String ticker, String question, String prompt) {
        String context = Recall.context(assets, ticker, question);
        String text = Scripted.marker(task, ticker) + (context.isBlank() ? "" : context + "\n") + prompt;
        String answer = model.chat(text);
        LOG.debug("{} on {}: {} chars in, {} chars out", task, ticker, text.length(), answer == null ? 0 : answer.length());
        return answer == null ? "" : answer;
    }

    /** Writes a hall record with the three tags and the knowledge lease. */
    public String writeKnowledge(Object record, String inquiryId, String ticker, String service) {
        return write(Hall.KNOWLEDGE, record, Leases.KNOWLEDGE, Tags.of(inquiryId, ticker, service));
    }

    public String write(String spaceName, Object record, Lease lease, Map<String, String> tags) {
        return space(spaceName).write(record, lease, tags).entryId().value();
    }
}
