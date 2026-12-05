package ai.badmonkey.agentspaces.superfriends.gpt;

import ai.badmonkey.agentspaces.agent.AgentSpaces;
import ai.badmonkey.agentspaces.springai.memory.FleetSessionAdvisors;
import ai.badmonkey.agentspaces.springai.worker.TakeLeaseAdvisor;
import ai.badmonkey.agentspaces.superfriends.common.Assets;
import ai.badmonkey.agentspaces.superfriends.common.Keys;
import ai.badmonkey.agentspaces.superfriends.wire.Hall;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.chat.client.advisor.api.Advisor;
import org.springframework.ai.chat.model.ChatModel;
import org.springframework.ai.embedding.EmbeddingModel;
import org.springframework.ai.openai.OpenAiChatModel;
import org.springframework.ai.openai.OpenAiChatOptions;
import org.springframework.ai.openai.OpenAiEmbeddingModel;
import org.springframework.ai.openai.OpenAiEmbeddingOptions;
import org.springframework.ai.vectorstore.SimpleVectorStore;
import org.springframework.ai.vectorstore.VectorStore;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.util.ArrayList;
import java.util.List;

/**
 * The peer's models and the beans the hall agents share. The provider {@link ChatModel} is the
 * one the fleet's {@code ModelServer} serves as {@code gpt-5}: Spring AI's OpenAI model built by
 * hand when {@code OPENAI_API_KEY} is set (no model starter), otherwise a {@link ScriptedChatModel}.
 * The embedding model behind the vector store follows the same rule.
 */
@Configuration(proxyBeanMethods = false)
public class GptConfig {

    private static final Logger log = LoggerFactory.getLogger(GptConfig.class);

    public static final String PEER = "gpt";

    @Bean
    public ChatModel gptChatModel(@Value("${superfriends.gpt.model:gpt-5}") String model) {
        if (Keys.has(Keys.OPENAI)) {
            log.info("gpt: live OpenAI model {}", model);
            return OpenAiChatModel.builder()
                    .options(OpenAiChatOptions.builder().apiKey(Keys.get(Keys.OPENAI)).model(model).build())
                    .build();
        }
        log.info("gpt: scripted model served as {} (set OPENAI_API_KEY for the live one)", model);
        return new ScriptedChatModel(PEER, model);
    }

    @Bean
    public EmbeddingModel gptEmbeddingModel(
            @Value("${superfriends.gpt.embedding-model:text-embedding-3-small}") String model) {
        if (Keys.has(Keys.OPENAI)) {
            return new OpenAiEmbeddingModel(OpenAiEmbeddingOptions.builder()
                    .apiKey(Keys.get(Keys.OPENAI)).model(model).build());
        }
        return new HashingEmbeddingModel(256);
    }

    /** The vector store the vector-store feature serves as the {@code vectors} asset. */
    @Bean
    public VectorStore vectorStore(EmbeddingModel gptEmbeddingModel) {
        return SimpleVectorStore.builder(gptEmbeddingModel).build();
    }

    /**
     * The hall agents' client over the provider model: the take-lease advisor renews a service's
     * take lease on every model round trip, and the fleet's session advisors keep one conversation per
     * inquiry in the {@code conversations} space when a call names its conversation id.
     */
    @Bean
    public ChatClient hallChatClient(@Qualifier("gptChatModel") ChatModel model,
                                     ObjectProvider<TakeLeaseAdvisor> takeLease,
                                     ObjectProvider<FleetSessionAdvisors> memory) {
        List<Advisor> advisors = new ArrayList<>();
        takeLease.ifAvailable(advisors::add);
        memory.ifAvailable(sessions -> advisors.addAll(sessions.advisors()));
        return ChatClient.builder(model).defaultAdvisors(advisors).build();
    }

    @Bean
    public HallModel hallModel(ChatClient hallChatClient) {
        return new HallModel(hallChatClient);
    }

    /** The two knowledge assets as this peer sees them, for "ask the graph first". */
    @Bean
    public Assets assets(AgentSpaces spaces) {
        AgentSpaces.GroupContext group = spaces.group(Hall.GROUP);
        return new Assets(group.space(Hall.DATA), group.discovery(), PEER);
    }
}
