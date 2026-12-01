package ai.badmonkey.agentspaces.superfriends.grok;

import ai.badmonkey.agentspaces.langchain4j.LangChain4jFleet;
import ai.badmonkey.agentspaces.superfriends.common.Keys;
import dev.langchain4j.model.chat.ChatModel;
import dev.langchain4j.model.chat.StreamingChatModel;
import dev.langchain4j.model.openai.OpenAiChatModel;
import dev.langchain4j.model.openai.OpenAiStreamingChatModel;

/**
 * The provider model behind the served name: xAI through LangChain4j's OpenAI client when
 * {@code XAI_API_KEY} is set, the scripted model otherwise. The model name comes from the
 * configuration either way.
 */
public final class Models {

    public static final String XAI_BASE_URL = "https://api.x.ai/v1";
    public static final String VENDOR = "grok";

    /** A model under its served name, with its streaming face, and whether it is the live provider. */
    public record Provider(String name, ChatModel chat, StreamingChatModel streaming, boolean live) {
    }

    private Models() {
    }

    public static Provider provider(LangChain4jFleet fleet, String modelName) {
        if (Keys.has(Keys.XAI)) {
            String key = Keys.get(Keys.XAI);
            ChatModel chat = OpenAiChatModel.builder()
                    .baseUrl(XAI_BASE_URL)
                    .apiKey(key)
                    .modelName(modelName)
                    .listeners(fleet.listeners())      // take-lease renewal and usage
                    .build();
            StreamingChatModel streaming = OpenAiStreamingChatModel.builder()
                    .baseUrl(XAI_BASE_URL)
                    .apiKey(key)
                    .modelName(modelName)
                    .build();
            return new Provider(modelName, chat, streaming, true);
        }
        ScriptedChatModel scripted = new ScriptedChatModel(modelName, VENDOR, fleet.listeners());
        return new Provider(modelName, scripted, scripted.streaming(), false);
    }
}
