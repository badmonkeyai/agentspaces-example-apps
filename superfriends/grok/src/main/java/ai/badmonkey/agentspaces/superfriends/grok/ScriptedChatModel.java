package ai.badmonkey.agentspaces.superfriends.grok;

import ai.badmonkey.agentspaces.superfriends.common.Scripted;
import dev.langchain4j.data.message.AiMessage;
import dev.langchain4j.data.message.ChatMessage;
import dev.langchain4j.data.message.UserMessage;
import dev.langchain4j.model.chat.ChatModel;
import dev.langchain4j.model.chat.StreamingChatModel;
import dev.langchain4j.model.chat.listener.ChatModelListener;
import dev.langchain4j.model.chat.request.ChatRequest;
import dev.langchain4j.model.chat.request.ChatRequestParameters;
import dev.langchain4j.model.chat.response.ChatResponse;
import dev.langchain4j.model.chat.response.StreamingChatResponseHandler;
import dev.langchain4j.model.output.FinishReason;
import dev.langchain4j.model.output.TokenUsage;

import java.util.List;

/**
 * The level-0 model (CONTRACT.md section 3): a LangChain4j {@link ChatModel} that answers
 * {@code Scripted.answer(vendor, lastUserText)} under the served model name with a few tokens of
 * usage, so the model service, lease renewal and usage accounting run without a key. The fleet's
 * listeners ride on it the way they ride on a provider model, and {@link #streaming()} is the same
 * answer in three pieces for the catalogue's streaming face.
 */
public final class ScriptedChatModel implements ChatModel {

    private final String modelName;
    private final String vendor;
    private final List<ChatModelListener> listeners;

    public ScriptedChatModel(String modelName, String vendor, List<ChatModelListener> listeners) {
        this.modelName = modelName;
        this.vendor = vendor;
        this.listeners = List.copyOf(listeners);
    }

    @Override
    public ChatRequestParameters defaultRequestParameters() {
        return ChatRequestParameters.builder().modelName(modelName).build();
    }

    @Override
    public List<ChatModelListener> listeners() {
        return listeners;
    }

    @Override
    public ChatResponse doChat(ChatRequest chatRequest) {
        String text = Scripted.answer(vendor, lastUserText(chatRequest.messages()));
        return ChatResponse.builder().aiMessage(AiMessage.from(text)).modelName(modelName)
                .tokenUsage(new TokenUsage(8, 4, 12)).finishReason(FinishReason.STOP).build();
    }

    /** The streaming face: the same answer in three partial responses. */
    public StreamingChatModel streaming() {
        return new StreamingChatModel() {
            @Override
            public void doChat(ChatRequest chatRequest, StreamingChatResponseHandler handler) {
                ChatResponse response = ScriptedChatModel.this.doChat(chatRequest);
                String text = response.aiMessage().text() == null ? "" : response.aiMessage().text();
                int third = Math.max(1, text.length() / 3);
                for (int i = 0; i < text.length(); i += third) {
                    handler.onPartialResponse(text.substring(i, Math.min(text.length(), i + third)));
                }
                handler.onCompleteResponse(response);
            }
        };
    }

    private static String lastUserText(List<ChatMessage> messages) {
        for (int i = messages.size() - 1; i >= 0; i--) {
            if (messages.get(i) instanceof UserMessage user) {
                return user.singleText();
            }
        }
        return "";
    }
}
