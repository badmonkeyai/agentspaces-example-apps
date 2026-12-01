package ai.badmonkey.agentspaces.superfriends.gpt;

import ai.badmonkey.agentspaces.superfriends.common.Scripted;
import org.springframework.ai.chat.messages.AssistantMessage;
import org.springframework.ai.chat.messages.Message;
import org.springframework.ai.chat.messages.MessageType;
import org.springframework.ai.chat.metadata.ChatResponseMetadata;
import org.springframework.ai.chat.metadata.DefaultUsage;
import org.springframework.ai.chat.model.ChatModel;
import org.springframework.ai.chat.model.ChatResponse;
import org.springframework.ai.chat.model.Generation;
import org.springframework.ai.chat.prompt.Prompt;

import java.util.List;

/**
 * The level-0 model: a Spring AI {@link ChatModel} whose answer is
 * {@link Scripted#answer(String, String)} for the last user message, so the services, the
 * ballot, the model server and the lease renewal all run the same code path as a live model.
 * The response names the served model and carries a token usage of a few tokens.
 */
public final class ScriptedChatModel implements ChatModel {

    private final String vendor;
    private final String modelName;

    public ScriptedChatModel(String vendor, String modelName) {
        this.vendor = vendor;
        this.modelName = modelName;
    }

    @Override
    public ChatResponse call(Prompt prompt) {
        String question = lastUserText(prompt);
        String answer = Scripted.answer(vendor, question);
        int promptTokens = Math.max(1, words(prompt.getContents()));
        int completionTokens = Math.max(1, words(answer));
        ChatResponseMetadata metadata = ChatResponseMetadata.builder()
                .model(modelName)
                .usage(new DefaultUsage(promptTokens, completionTokens))
                .build();
        return new ChatResponse(List.of(new Generation(new AssistantMessage(answer))), metadata);
    }

    /** The last user message's text: with chat memory on, earlier turns carry earlier markers. */
    private static String lastUserText(Prompt prompt) {
        List<Message> messages = prompt.getInstructions();
        for (int i = messages.size() - 1; i >= 0; i--) {
            Message m = messages.get(i);
            if (m.getMessageType() == MessageType.USER) {
                return m.getText();
            }
        }
        return prompt.getContents();
    }

    private static int words(String s) {
        return s == null || s.isBlank() ? 0 : s.trim().split("\\s+").length;
    }
}
