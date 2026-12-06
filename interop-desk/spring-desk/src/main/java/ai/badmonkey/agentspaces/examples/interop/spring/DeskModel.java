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
package ai.badmonkey.agentspaces.examples.interop.spring;

import org.springframework.ai.chat.messages.AssistantMessage;
import org.springframework.ai.chat.messages.Message;
import org.springframework.ai.chat.messages.MessageType;
import org.springframework.ai.chat.messages.part.OpaquePayload;
import org.springframework.ai.chat.messages.part.ReasoningPart;
import org.springframework.ai.chat.model.ChatModel;
import org.springframework.ai.chat.model.ChatResponse;
import org.springframework.ai.chat.model.Generation;
import org.springframework.ai.chat.prompt.Prompt;

import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * The model the desk's model server serves: scripted, so the example runs with no key and no token, and shaped like a
 * reasoning model, so every answer carries reasoning signed by its provider, which every framework must keep. It answers
 * by the last user line: a classification asks for a topic, the specialist's line for the specialist's turn, anything
 * else is the customer's and gets the desk's reply, which repeats the card and email the customer gave (the guardrail's
 * job is to keep them out of the answer).
 */
public final class DeskModel implements ChatModel {

    private static final Pattern CARD = Pattern.compile("\\b(?:\\d[ -]?){13,16}\\b");
    private static final Pattern EMAIL = Pattern.compile("[\\w.+-]+@[\\w-]+(?:\\.[\\w-]+)+");

    @Override
    public ChatResponse call(Prompt prompt) {
        List<Message> messages = prompt.getInstructions();
        String last = messages.stream().filter(m -> m.getMessageType() == MessageType.USER).map(Message::getText)
                .reduce((a, b) -> b).orElse("");
        long earlier = messages.size() - 1;
        String text;
        String thought;
        if (last.startsWith("Classify")) {
            String lower = last.toLowerCase(Locale.ROOT);
            text = lower.contains("charge") || lower.contains("refund") ? "billing"
                    : lower.contains("deliver") || lower.contains("parcel") ? "delivery" : "account";
            thought = "the case mentions " + text + " words";
        } else if (last.startsWith("As the billing specialist")) {
            text = "Billing specialist: a duplicate charge reverses within 3 to 5 business days; "
                    + "I read the " + earlier + " earlier turns of this case.";
            thought = "the desk already answered; add the timing";
        } else {
            Matcher card = CARD.matcher(last);
            Matcher email = EMAIL.matcher(last);
            text = "Desk: sorry about the double charge. We refunded it to card "
                    + (card.find() ? card.group().trim() : "on file") + " and will confirm to "
                    + (email.find() ? email.group() : "your email") + ".";
            thought = "a duplicate charge; refund it and confirm";
        }
        AssistantMessage answer = AssistantMessage.builder()
                .reasoning(new ReasoningPart(thought, "", new OpaquePayload("anthropic", "signature", "sig-desk-model"),
                        Map.of("provider", "anthropic")))
                .content(text).build();
        return new ChatResponse(List.of(new Generation(answer)));
    }
}
