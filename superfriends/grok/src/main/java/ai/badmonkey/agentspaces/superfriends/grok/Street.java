package ai.badmonkey.agentspaces.superfriends.grok;

import ai.badmonkey.agentspaces.superfriends.common.Assets;
import ai.badmonkey.agentspaces.superfriends.common.Recall;
import ai.badmonkey.agentspaces.superfriends.common.Scripted;
import dev.langchain4j.model.chat.ChatModel;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.Objects;

/**
 * What every grok agent shares: the peer's model and the hall's assets. {@link #ask} builds the
 * prompt the contract prescribes (the task marker on its own line, then what the graph already
 * knows, then the question) and never throws, so a service still returns its {@code ServiceDone}
 * and a ballot still casts {@code hold} when the model or the graph is unreachable.
 */
public final class Street {

    private static final Logger LOG = LoggerFactory.getLogger(Street.class);

    private final ChatModel model;
    private final Assets assets;

    public Street(ChatModel model, Assets assets) {
        this.model = Objects.requireNonNull(model, "model");
        this.assets = Objects.requireNonNull(assets, "assets");
    }

    /** One model call: {@code Scripted.marker(task, ticker)}, the recalled context, the prompt. */
    public String ask(String task, String ticker, String question, String prompt) {
        String context = recall(ticker, question);
        String text = Scripted.marker(task, ticker) + (context.isEmpty() ? "" : context + "\n") + prompt;
        try {
            String answer = model.chat(text);
            return answer == null ? "" : answer;
        } catch (RuntimeException e) {
            LOG.warn("model call for task {} on {} failed: {}", task, ticker, e.toString());
            return "";
        }
    }

    /** Ask the graph first (CONTRACT.md section 6); empty when no asset answers. */
    public String recall(String ticker, String question) {
        try {
            return Recall.context(assets, ticker, question);
        } catch (RuntimeException e) {
            LOG.warn("recall for {} failed: {}", ticker, e.toString());
            return "";
        }
    }

    public Assets assets() {
        return assets;
    }

    public ChatModel model() {
        return model;
    }
}
