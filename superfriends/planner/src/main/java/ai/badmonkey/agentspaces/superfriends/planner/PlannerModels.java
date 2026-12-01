package ai.badmonkey.agentspaces.superfriends.planner;

import ai.badmonkey.agentspaces.superfriends.common.Keys;
import org.springframework.ai.chat.model.ChatModel;
import org.springframework.ai.openai.OpenAiChatModel;
import org.springframework.ai.openai.OpenAiChatOptions;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * The planner's provider model. Spring AI's {@code ChatClientAutoConfiguration} needs exactly one
 * non-fallback {@code ChatModel} bean to build {@code ChatClient.Builder}; the fleet's
 * {@code FleetChatModel} is registered as a {@code @Fallback}, so this bean is the one the
 * builder gets. A caller that wants the fleet injects {@code FleetChatModel} explicitly.
 *
 * <p>Level 0 (no {@code OPENAI_API_KEY}): the scripted model. Live: a hand-built OpenAI model,
 * as opscenter's {@code Models} does, with no Spring AI model starter.
 */
@Configuration(proxyBeanMethods = false)
public class PlannerModels {

    @Bean
    public ChatModel plannerChatModel(PlannerProperties properties) {
        if (Keys.has(Keys.OPENAI)) {
            return OpenAiChatModel.builder()
                    .options(OpenAiChatOptions.builder()
                            .apiKey(Keys.get(Keys.OPENAI))
                            .model(properties.model())
                            .temperature(0.1)
                            .build())
                    .build();
        }
        return new ScriptedChatModel(HallConfiguration.PEER, properties.model());
    }
}
