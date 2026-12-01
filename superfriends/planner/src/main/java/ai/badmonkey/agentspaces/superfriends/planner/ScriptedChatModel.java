package ai.badmonkey.agentspaces.superfriends.planner;

import ai.badmonkey.agentspaces.superfriends.common.Scripted;
import org.springframework.ai.chat.messages.AssistantMessage;
import org.springframework.ai.chat.messages.UserMessage;
import org.springframework.ai.chat.metadata.ChatResponseMetadata;
import org.springframework.ai.chat.metadata.DefaultUsage;
import org.springframework.ai.chat.model.ChatModel;
import org.springframework.ai.chat.model.ChatResponse;
import org.springframework.ai.chat.model.Generation;
import org.springframework.ai.chat.prompt.ChatOptions;
import org.springframework.ai.chat.prompt.Prompt;

import java.util.List;
import java.util.Objects;

/**
 * The level-0 model (CONTRACT.md section 3): answers {@code Scripted.answer(vendor, lastUserText)},
 * reports the configured model name and a token usage of a few tokens.
 */
public final class ScriptedChatModel implements ChatModel {

    private final String vendor;
    private final String model;

    public ScriptedChatModel(String vendor, String model) {
        this.vendor = Objects.requireNonNull(vendor, "vendor");
        this.model = Objects.requireNonNull(model, "model");
    }

    @Override
    public ChatResponse call(Prompt prompt) {
        List<UserMessage> users = prompt.getUserMessages();
        String text = users.isEmpty() ? prompt.getContents() : users.get(users.size() - 1).getText();
        String answer = Scripted.answer(vendor, text);
        ChatResponseMetadata metadata = ChatResponseMetadata.builder()
                .model(model)
                .usage(new DefaultUsage(tokens(text), tokens(answer)))
                .build();
        return new ChatResponse(List.of(new Generation(new AssistantMessage(answer))), metadata);
    }

    @Override
    public ChatOptions getDefaultOptions() {
        return ChatOptions.builder().model(model).build();
    }

    private static int tokens(String s) {
        return s == null || s.isBlank() ? 1 : Math.max(1, s.trim().split("\\s+").length);
    }
}
