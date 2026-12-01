/*
 * Copyright 2026 Bad Monkey, Inc.
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *     http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */
package ai.badmonkey.agentspaces.opscenter.models;

import ai.badmonkey.agentspaces.springai.worker.TakeLeaseAdvisor;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.chat.model.ChatModel;
import org.springframework.ai.openai.OpenAiChatModel;
import org.springframework.ai.openai.OpenAiChatOptions;
import org.springframework.scheduling.TaskScheduler;
import org.springframework.scheduling.concurrent.SimpleAsyncTaskScheduler;

import java.time.Duration;
import java.util.Map;
import java.util.function.Function;

/**
 * Where the agents get their models. One {@link ChatClient} per role, built over either
 * a live OpenAI model (when {@code OPENAI_API_KEY} is set) or a {@link ScriptedChatModel}.
 * Every worker client carries the {@link TakeLeaseAdvisor} from agentspaces-springai: a
 * {@code @SpaceTake} method that calls the model renews its take lease on every model
 * round trip, so a long think does not let the lease lapse under a healthy worker.
 */
public final class Models {

    public static final String OPENAI_API_KEY = "OPENAI_API_KEY";
    public static final String OPENAI_MODEL = "OPSCENTER_OPENAI_MODEL";
    public static final String THINK_MILLIS = "OPSCENTER_THINK_MILLIS";

    private final Function<String, ChatModel> models;
    private final TaskScheduler scheduler;
    private final String name;

    private Models(String name, Function<String, ChatModel> models) {
        this.name = name;
        this.models = models;
        SimpleAsyncTaskScheduler scheduler = new SimpleAsyncTaskScheduler();
        scheduler.setVirtualThreads(true);
        scheduler.setThreadNamePrefix("take-lease-");
        this.scheduler = scheduler;
    }

    /** Live OpenAI when the key is present, otherwise the script. */
    public static Models fromEnvironment() {
        return fromEnvironment(System.getenv());
    }

    static Models fromEnvironment(Map<String, String> env) {
        String key = env.get(OPENAI_API_KEY);
        if (key == null || key.isBlank()) {
            long think = Long.parseLong(env.getOrDefault(THINK_MILLIS, "1200"));
            return scripted(Duration.ofMillis(think));
        }
        String model = env.getOrDefault(OPENAI_MODEL, "gpt-4.1-mini");
        return new Models("openai:" + model, role -> OpenAiChatModel.builder()
                .options(OpenAiChatOptions.builder().apiKey(key).model(model).temperature(0.1).build())
                .build());
    }

    /** Scripted answers for every role, with the given think time per call. */
    public static Models scripted(Duration thinkTime) {
        return new Models("scripted", role -> new ScriptedChatModel(role, thinkTime));
    }

    public String name() {
        return name;
    }

    /** A plain client for the role: structured output, no lease handling. */
    public ChatClient chat(String role) {
        return ChatClient.builder(models.apply(role)).build();
    }

    /** A worker's client: the same, plus the advisor that renews the surrounding take lease. */
    public ChatClient worker(String role) {
        return ChatClient.builder(models.apply(role))
                .defaultAdvisors(new TakeLeaseAdvisor(scheduler, Duration.ofSeconds(30)))
                .build();
    }

    /** The raw model for a role, for callers that wrap models themselves (Embabel's LLM service). */
    public ChatModel model(String role) {
        return models.apply(role);
    }
}
