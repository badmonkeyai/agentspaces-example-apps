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

import ai.badmonkey.agentspaces.examples.interop.wire.Desk;
import org.springframework.ai.chat.messages.AssistantMessage;
import org.springframework.ai.chat.messages.Message;
import org.springframework.ai.chat.messages.MessageType;
import org.springframework.ai.chat.messages.part.OpaquePayload;
import org.springframework.ai.chat.messages.part.ReasoningPart;
import org.springframework.ai.chat.metadata.ChatResponseMetadata;
import org.springframework.ai.chat.metadata.DefaultUsage;
import org.springframework.ai.chat.model.ChatModel;
import org.springframework.ai.chat.model.ChatResponse;
import org.springframework.ai.chat.model.Generation;
import org.springframework.ai.chat.prompt.Prompt;
import reactor.core.publisher.Flux;

import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * The model the desk's model server serves: scripted, so the example runs with no key and no token, and shaped like a
 * reasoning model, so every answer carries reasoning signed by its provider, which every framework must keep. It answers
 * by the last user line across billing, delivery, account, and promise-refusal cases, populates
 * {@link ChatResponseMetadata} (model name and token usage), and supports streaming.
 */
public final class DeskModel implements ChatModel {

    private static final Pattern CARD = Pattern.compile("\\b(?:\\d[ -]?){13,16}\\b");
    private static final Pattern EMAIL = Pattern.compile("[\\w.+-]+@[\\w-]+(?:\\.[\\w-]+)+");

    @Override
    public ChatResponse call(Prompt prompt) {
        List<Message> messages = prompt.getInstructions();
        String last = messages.stream().filter(m -> m.getMessageType() == MessageType.USER).map(Message::getText)
                .reduce((a, b) -> b).orElse("");
        long conversational = messages.stream()
                .filter(m -> m.getMessageType() == MessageType.USER || m.getMessageType() == MessageType.ASSISTANT)
                .count();
        long earlier = Math.max(0, conversational - 1);
        String lower = last.toLowerCase(Locale.ROOT);
        String text;
        String thought;
        if (last.startsWith("Classify")) {
            int colon = lower.indexOf(':');
            String body = colon >= 0 ? lower.substring(colon + 1) : lower;
            text = body.contains("charge") || body.contains("refund") ? "billing"
                    : body.contains("deliver") || body.contains("parcel") ? "delivery" : "account";
            thought = "the case mentions " + text + " words";
        } else if (last.startsWith("As the billing specialist")) {
            text = "Billing specialist: a duplicate charge reverses within 3 to 5 business days; "
                    + "I read the " + earlier + " earlier turns of this case.";
            thought = "the desk already answered; add the timing";
        } else if (last.startsWith("As the delivery specialist")) {
            text = "Delivery specialist: a replacement parcel ships within 24 hours; "
                    + "I read the " + earlier + " earlier turns of this case.";
            thought = "the desk logged the missing parcel; add replacement timing";
        } else if (last.startsWith("As the account specialist")) {
            text = "Account specialist: your account review completes within 1 business day; "
                    + "I read the " + earlier + " earlier turns of this case.";
            thought = "the desk acknowledged the account inquiry; add review timing";
        } else if (lower.contains("guarantee") || lower.contains("promise")) {
            text = "Desk: we guarantee an immediate credit on your account today.";
            thought = "draft makes a guarantee so the guardrail screens it";
        } else if (lower.contains("deliver") || lower.contains("parcel")) {
            Matcher card = CARD.matcher(last);
            Matcher email = EMAIL.matcher(last);
            text = "Desk: sorry your parcel has not arrived. We started a carrier trace for card "
                    + (card.find() ? card.group().trim() : "on file") + " and will confirm to "
                    + (email.find() ? email.group() : "your email") + ".";
            thought = "a missing parcel; open a trace and confirm";
        } else if (lower.contains("charge") || lower.contains("refund")) {
            Matcher card = CARD.matcher(last);
            Matcher email = EMAIL.matcher(last);
            text = "Desk: sorry about the double charge. We refunded it to card "
                    + (card.find() ? card.group().trim() : "on file") + " and will confirm to "
                    + (email.find() ? email.group() : "your email") + ".";
            thought = "a duplicate charge; refund it and confirm";
        } else {
            text = "Desk: we received your account request and updated your case notes.";
            thought = "general account request; acknowledge cleanly";
        }
        AssistantMessage answer = AssistantMessage.builder()
                .reasoning(new ReasoningPart(thought, "", new OpaquePayload("anthropic", "signature", "sig-desk-model"),
                        Map.of("provider", "anthropic")))
                .content(text).build();
        int promptTokens = Math.max(1, last.length() / 4);
        int completionTokens = Math.max(1, (text.length() + thought.length()) / 4);
        ChatResponseMetadata metadata = ChatResponseMetadata.builder()
                .model(Desk.MODEL)
                .usage(new DefaultUsage(promptTokens, completionTokens))
                .build();
        return new ChatResponse(List.of(new Generation(answer)), metadata);
    }

    @Override
    public Flux<ChatResponse> stream(Prompt prompt) {
        return Flux.just(call(prompt));
    }
}
