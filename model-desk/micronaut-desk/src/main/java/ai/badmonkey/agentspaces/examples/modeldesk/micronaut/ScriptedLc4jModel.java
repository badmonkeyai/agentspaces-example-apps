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

package ai.badmonkey.agentspaces.examples.modeldesk.micronaut;

import ai.badmonkey.agentspaces.examples.modeldesk.wire.Script;
import dev.langchain4j.agent.tool.ToolExecutionRequest;
import dev.langchain4j.data.message.AiMessage;
import dev.langchain4j.data.message.ChatMessage;
import dev.langchain4j.data.message.SystemMessage;
import dev.langchain4j.data.message.ToolExecutionResultMessage;
import dev.langchain4j.data.message.UserMessage;
import dev.langchain4j.model.chat.ChatModel;
import dev.langchain4j.model.chat.request.ChatRequest;
import dev.langchain4j.model.chat.response.ChatResponse;
import dev.langchain4j.model.output.TokenUsage;

import java.util.ArrayList;
import java.util.List;

/**
 * The LangChain4j model server's provider for one model: the shared {@link Script}, so it answers as the Spring AI
 * server does, and the desk's model fails over between them without its answers changing.
 */
public final class ScriptedLc4jModel implements ChatModel {

    private final String model;
    private final List<dev.langchain4j.model.chat.listener.ChatModelListener> listeners;

    /**
     * @param listeners told of each call, as a provider's chat model tells them: the fleet usage listener records a
     *                  {@code ModelUsage} per call
     */
    public ScriptedLc4jModel(String model, List<dev.langchain4j.model.chat.listener.ChatModelListener> listeners) {
        this.model = model;
        this.listeners = List.copyOf(listeners);
    }

    @Override
    public List<dev.langchain4j.model.chat.listener.ChatModelListener> listeners() {
        return listeners;
    }

    @Override
    public ChatResponse doChat(ChatRequest request) {
        Script.Answer a = Script.answer(model, messages(request.messages()));
        AiMessage.Builder b = AiMessage.builder().thinking(a.reasoning());
        if (a.asksForTools()) {
            b.toolExecutionRequests(a.calls().stream().map(c -> ToolExecutionRequest.builder().id(c.id()).name(c.name())
                    .arguments(c.arguments()).build()).toList());
        } else {
            b.text(a.text());
        }
        return ChatResponse.builder().aiMessage(b.build()).modelName(model)
                .tokenUsage(new TokenUsage(a.promptTokens(), a.completionTokens())).build();
    }

    static List<Script.Msg> messages(List<ChatMessage> messages) {
        List<Script.Msg> out = new ArrayList<>(messages.size());
        for (ChatMessage m : messages) {
            switch (m) {
                case UserMessage u -> out.add(new Script.Msg("user", u.hasSingleText() ? u.singleText() : u.toString(),
                        List.of(), List.of()));
                case SystemMessage s -> out.add(new Script.Msg("system", s.text(), List.of(), List.of()));
                case AiMessage a -> out.add(new Script.Msg("assistant", a.text(), a.hasToolExecutionRequests()
                        ? a.toolExecutionRequests().stream().map(r -> new Script.Call(r.id(), r.name(), r.arguments())).toList()
                        : List.of(), List.of()));
                case ToolExecutionResultMessage t -> out.add(new Script.Msg("tool", "", List.of(),
                        List.of(new Script.Result(t.id(), t.toolName(), t.text()))));
                default -> {
                }
            }
        }
        return out;
    }
}
