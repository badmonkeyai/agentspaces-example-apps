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
package ai.badmonkey.agentspaces.examples.rerank;

import dev.langchain4j.data.message.AiMessage;
import dev.langchain4j.data.message.ChatMessage;
import dev.langchain4j.data.message.UserMessage;
import dev.langchain4j.model.chat.ChatModel;
import dev.langchain4j.model.chat.request.ChatRequest;
import dev.langchain4j.model.chat.response.ChatResponse;
import dev.langchain4j.model.output.TokenUsage;

/**
 * A stand-in for the Gemini chat model when no key is set: it answers with the
 * first sentence of the first page the retrieval augmentor put in the prompt,
 * and names the page, so the keyless demo shows which page reached the answer.
 */
public final class FixtureChatModel implements ChatModel {

    public static final String NAME = "fixture-chat";
    private static final String MARKER = "Answer using the following information:";

    @Override
    public ChatResponse doChat(ChatRequest request) {
        String prompt = "";
        for (ChatMessage message : request.messages()) {
            if (message instanceof UserMessage user && user.hasSingleText()) {
                prompt = user.singleText();
            }
        }
        int at = prompt.indexOf(MARKER);
        String answer;
        if (at < 0) {
            answer = "The handbook has nothing on that.";
        } else {
            String context = prompt.substring(at + MARKER.length()).strip();
            String title = context.lines().findFirst().orElse("").replaceFirst("^#\\s*", "");
            String body = context.lines().skip(1).filter(line -> !line.isBlank()).findFirst().orElse("");
            int stop = body.indexOf(". ");
            answer = "From \"" + title + "\": " + (stop > 0 ? body.substring(0, stop + 1) : body);
        }
        return ChatResponse.builder().aiMessage(AiMessage.from(answer)).modelName(NAME)
                .tokenUsage(new TokenUsage(prompt.length() / 4, answer.length() / 4)).build();
    }
}
