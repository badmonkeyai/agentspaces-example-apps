/*
 * Copyright 2026 Bad Monkey, Inc.
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *      https://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */

package ai.badmonkey.agentspaces.examples.modeldesk.spring;

import ai.badmonkey.agentspaces.examples.modeldesk.wire.Script;
import org.springframework.ai.chat.messages.AssistantMessage;
import org.springframework.ai.chat.messages.Message;
import org.springframework.ai.chat.messages.SystemMessage;
import org.springframework.ai.chat.messages.ToolResponseMessage;
import org.springframework.ai.chat.messages.UserMessage;
import org.springframework.ai.chat.messages.part.OpaquePayload;
import org.springframework.ai.chat.messages.part.ReasoningPart;
import org.springframework.ai.chat.metadata.ChatResponseMetadata;
import org.springframework.ai.chat.metadata.DefaultUsage;
import org.springframework.ai.chat.model.ChatModel;
import org.springframework.ai.chat.model.ChatResponse;
import org.springframework.ai.chat.model.Generation;
import org.springframework.ai.chat.prompt.Prompt;
import reactor.core.publisher.Flux;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * The Spring AI model server's provider: the shared {@link Script}, so it answers as the LangChain4j server does. It
 * answers by the model the request names ({@code desk-model}, {@code reviewer-a}), with tool calls when the script asks
 * for one, and reasoning signed as a reasoning model's would be.
 */
public final class ScriptedChatModel implements ChatModel {

    private final String fallbackModel;
    private final io.micrometer.observation.ObservationRegistry observations;

    /**
     * @param observations where each call is observed, as a provider's chat model does: the fleet usage meter records
     *                     a {@code ModelUsage} per call from it
     */
    public ScriptedChatModel(String fallbackModel, io.micrometer.observation.ObservationRegistry observations) {
        this.fallbackModel = fallbackModel;
        this.observations = observations;
    }

    @Override
    public ChatResponse call(Prompt prompt) {
        org.springframework.ai.chat.observation.ChatModelObservationContext context =
                org.springframework.ai.chat.observation.ChatModelObservationContext.builder().prompt(prompt)
                        .provider("scripted").build();
        return io.micrometer.observation.Observation.createNotStarted("gen_ai.client.operation", () -> context,
                observations).observe(() -> {
                    ChatResponse response = answer(prompt);
                    context.setResponse(response);
                    return response;
                });
    }

    private ChatResponse answer(Prompt prompt) {
        String model = prompt.getOptions() != null && prompt.getOptions().getModel() != null
                && !prompt.getOptions().getModel().isBlank() ? prompt.getOptions().getModel() : fallbackModel;
        Script.Answer a = Script.answer(model, messages(prompt.getInstructions()));
        AssistantMessage.Builder<?> b = AssistantMessage.builder().content(a.text())
                .reasoning(new ReasoningPart(a.reasoning(), "", new OpaquePayload("scripted", "signature", "sig-" + model),
                        Map.of("provider", "scripted")));
        if (a.asksForTools()) {
            b.toolCalls(a.calls().stream()
                    .map(c -> new AssistantMessage.ToolCall(c.id(), "function", c.name(), c.arguments())).toList());
        }
        ChatResponseMetadata metadata = ChatResponseMetadata.builder().model(model)
                .usage(new DefaultUsage(a.promptTokens(), a.completionTokens())).build();
        return new ChatResponse(List.of(new Generation(b.build())), metadata);
    }

    @Override
    public Flux<ChatResponse> stream(Prompt prompt) {
        return Flux.just(call(prompt));
    }

    static List<Script.Msg> messages(List<Message> messages) {
        List<Script.Msg> out = new ArrayList<>(messages.size());
        for (Message m : messages) {
            switch (m) {
                case UserMessage u -> out.add(new Script.Msg("user", u.getText(), List.of(), List.of()));
                case SystemMessage s -> out.add(new Script.Msg("system", s.getText(), List.of(), List.of()));
                case AssistantMessage a -> out.add(new Script.Msg("assistant", a.getText(),
                        a.getToolCalls().stream().map(c -> new Script.Call(c.id(), c.name(), c.arguments())).toList(),
                        List.of()));
                case ToolResponseMessage t -> out.add(new Script.Msg("tool", "", List.of(),
                        t.getResponses().stream().map(r -> new Script.Result(r.id(), r.name(), r.responseData())).toList()));
                default -> out.add(new Script.Msg("user", m.getText(), List.of(), List.of()));
            }
        }
        return out;
    }
}
