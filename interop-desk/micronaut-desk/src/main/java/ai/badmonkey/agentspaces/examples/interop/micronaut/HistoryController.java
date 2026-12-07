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
package ai.badmonkey.agentspaces.examples.interop.micronaut;

import ai.badmonkey.agentspaces.examples.interop.wire.Desk;
import ai.badmonkey.agentspaces.langchain4j.memory.SpaceSessionStore;
import ai.badmonkey.agentspaces.langchain4j.model.WireMapping;
import dev.langchain4j.data.message.AiMessage;
import dev.langchain4j.data.message.ChatMessage;
import dev.langchain4j.data.message.TextContent;
import dev.langchain4j.data.message.UserMessage;
import io.micronaut.http.annotation.Controller;
import io.micronaut.http.annotation.Get;
import io.micronaut.scheduling.TaskExecutors;
import io.micronaut.scheduling.annotation.ExecuteOn;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * The conversation history, in Micronaut: the case's conversation as LangChain4j memory reads it from the fleet's
 * session log (the bridge's {@code SpaceSessionStore} bean), every turn whichever framework wrote it. Blocking space
 * reads run off Netty's event loop ({@link ExecuteOn}).
 */
@Controller("/cases")
public class HistoryController {

    private final SpaceSessionStore store;

    public HistoryController(SpaceSessionStore store) {
        this.store = store;
    }

    /** The case's turns, oldest first: the role, the text, and the model's reasoning with its signature when it has one. */
    @Get("/{caseId}/history")
    @ExecuteOn(TaskExecutors.BLOCKING)
    public List<Map<String, Object>> history(String caseId) {
        return store.getMessages(Desk.session(caseId)).stream().map(HistoryController::turn).toList();
    }

    static Map<String, Object> turn(ChatMessage message) {
        Map<String, Object> turn = new LinkedHashMap<>();
        turn.put("role", message.type().name().toLowerCase(Locale.ROOT));
        switch (message) {
            case UserMessage user -> turn.put("text", user.contents().stream()
                    .filter(TextContent.class::isInstance)
                    .map(c -> ((TextContent) c).text())
                    .collect(Collectors.joining("\n")));
            case AiMessage ai -> {
                turn.put("text", ai.text());
                if (ai.thinking() != null) {
                    turn.put("thinking", ai.thinking());
                    Object signature = reasoningSignature(ai.attributes());
                    if (signature != null) {
                        turn.put("signature", signature);
                    }
                }
            }
            default -> turn.put("text", String.valueOf(message));
        }
        return turn;
    }

    private static Object reasoningSignature(Map<String, Object> attributes) {
        if (attributes == null || attributes.isEmpty()) {
            return null;
        }
        Object anthropic = attributes.get(WireMapping.PAYLOAD_PREFIX + "anthropic.signature");
        if (anthropic != null) {
            return anthropic;
        }
        for (Map.Entry<String, Object> entry : attributes.entrySet()) {
            if (entry.getKey().startsWith(WireMapping.PAYLOAD_PREFIX) && entry.getValue() != null) {
                return entry.getValue();
            }
        }
        return null;
    }
}
