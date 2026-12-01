package ai.badmonkey.agentspaces.superfriends.gpt;

import ai.badmonkey.agentspaces.superfriends.common.Scripted;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.chat.client.advisor.api.MemoryAdvisor;

/**
 * One model call as a hall service makes it: the prompt starts with
 * {@link Scripted#marker(String, String)} on its own line (a live model ignores it, the scripted
 * one answers from it), then the recall context, then the ask; the conversation id is the
 * inquiry id, so every peer working the inquiry shares one conversation in the fleet's memory.
 */
public final class HallModel {

    private final ChatClient chat;

    public HallModel(ChatClient chat) {
        this.chat = chat;
    }

    public String ask(String task, String ticker, String inquiryId, String context, String prompt) {
        StringBuilder text = new StringBuilder(Scripted.marker(task, ticker));
        if (context != null && !context.isBlank()) {
            text.append(context).append('\n');
        }
        text.append(prompt);
        String answer = chat.prompt()
                .user(text.toString())
                .advisors(a -> a.param(MemoryAdvisor.CONVERSATION_ID, inquiryId))
                .call()
                .content();
        return answer == null ? "" : answer;
    }
}
