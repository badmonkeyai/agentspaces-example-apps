package ai.badmonkey.agentspaces.superfriends.claude;

import dev.langchain4j.model.chat.StreamingChatModel;
import dev.langchain4j.model.chat.request.ChatRequest;
import dev.langchain4j.model.chat.request.ChatRequestParameters;
import dev.langchain4j.model.chat.response.ChatResponse;
import dev.langchain4j.model.chat.response.StreamingChatResponseHandler;
import io.micronaut.context.annotation.Primary;
import io.micronaut.context.annotation.Requires;
import jakarta.inject.Named;
import jakarta.inject.Singleton;

/**
 * The streaming twin of {@link ScriptedModel}, so a fleet caller that streams
 * {@code claude-opus-4-6} gets one partial response and then the whole answer. The model-server
 * catalogue pairs it with the chat model by bean name.
 */
@Singleton
@Primary
@Named("default")
@Requires(property = "superfriends.scripted", value = "true")
public class ScriptedStreamingModel implements StreamingChatModel {

    private final ScriptedModel model;

    public ScriptedStreamingModel(ScriptedModel model) {
        this.model = model;
    }

    @Override
    public void doChat(ChatRequest request, StreamingChatResponseHandler handler) {
        ChatResponse response = model.doChat(request);
        handler.onPartialResponse(response.aiMessage().text());
        handler.onCompleteResponse(response);
    }

    @Override
    public ChatRequestParameters defaultRequestParameters() {
        return model.defaultRequestParameters();
    }
}
