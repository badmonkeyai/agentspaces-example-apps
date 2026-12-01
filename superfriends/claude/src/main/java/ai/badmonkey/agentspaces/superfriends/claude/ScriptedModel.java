package ai.badmonkey.agentspaces.superfriends.claude;

import ai.badmonkey.agentspaces.superfriends.common.Scripted;
import dev.langchain4j.data.message.AiMessage;
import dev.langchain4j.data.message.ChatMessage;
import dev.langchain4j.data.message.UserMessage;
import dev.langchain4j.model.chat.ChatModel;
import dev.langchain4j.model.chat.listener.ChatModelListener;
import dev.langchain4j.model.chat.request.ChatRequest;
import dev.langchain4j.model.chat.request.ChatRequestParameters;
import dev.langchain4j.model.chat.response.ChatResponse;
import dev.langchain4j.model.output.FinishReason;
import dev.langchain4j.model.output.TokenUsage;
import io.micronaut.context.annotation.Primary;
import io.micronaut.context.annotation.Property;
import io.micronaut.context.annotation.Requires;
import jakarta.inject.Named;
import jakarta.inject.Singleton;

import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * The level-0 model (CONTRACT.md section 3): answers {@code Scripted.answer("claude", last user
 * text)} under the served model name, with a token usage of a few tokens so the usage sink has
 * something to count. Like a provider builder it takes every {@link ChatModelListener} bean (the
 * take-lease renewal, the usage listener). The model-server catalogue maps it by the model name
 * its default request parameters report.
 */
@Singleton
@Primary
@Named("default")
@Requires(property = "superfriends.scripted", value = "true")
public class ScriptedModel implements ChatModel {

    private final String vendor;
    private final String modelName;
    private final List<ChatModelListener> listeners;
    private final AtomicInteger calls = new AtomicInteger();

    public ScriptedModel(@Property(name = "superfriends.vendor", defaultValue = "claude") String vendor,
                         @Property(name = "superfriends.model", defaultValue = "claude-opus-4-6") String modelName,
                         List<ChatModelListener> listeners) {
        this.vendor = vendor;
        this.modelName = modelName;
        this.listeners = List.copyOf(listeners);
    }

    @Override
    public List<ChatModelListener> listeners() {
        return listeners;
    }

    @Override
    public ChatResponse doChat(ChatRequest request) {
        calls.incrementAndGet();
        String answer = Scripted.answer(vendor, lastUserText(request.messages()));
        int in = Math.max(1, lastUserText(request.messages()).length() / 4);
        int out = Math.max(1, answer.length() / 4);
        return ChatResponse.builder()
                .aiMessage(AiMessage.from(answer))
                .modelName(modelName)
                .tokenUsage(new TokenUsage(in, out, in + out))
                .finishReason(FinishReason.STOP)
                .build();
    }

    @Override
    public ChatRequestParameters defaultRequestParameters() {
        return ChatRequestParameters.builder().modelName(modelName).build();
    }

    /** How many times this model has answered; the test reads it through the space, not here. */
    public int calls() {
        return calls.get();
    }

    static String lastUserText(List<ChatMessage> messages) {
        for (int i = messages.size() - 1; i >= 0; i--) {
            if (messages.get(i) instanceof UserMessage user) {
                return user.singleText();
            }
        }
        return "";
    }
}
