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
package ai.badmonkey.agentspaces.examples.jev;

import org.springframework.ai.chat.messages.AssistantMessage;
import org.springframework.ai.chat.model.ChatModel;
import org.springframework.ai.chat.model.ChatResponse;
import org.springframework.ai.chat.model.Generation;
import org.springframework.ai.chat.prompt.ChatOptions;
import org.springframework.ai.chat.prompt.Prompt;
import org.springframework.ai.model.tool.ToolCallingChatOptions;

import java.util.Locale;
import java.util.concurrent.atomic.AtomicLong;

/**
 * A stand-in for Claude Haiku on the model-server peer, so the fleet runs with no key and
 * the test is deterministic. It answers through the same path a live model does: the
 * drafter's {@code ChatClient} writes a {@code ModelRequest} into the fleet, the
 * {@code ModelServer} takes it and calls this bean, and the response travels back as an
 * entry. Its first draft for a double-charge ticket is generic on purpose, so the judge has
 * something to fail; the retry, which carries the judge's feedback in its prompt, is specific.
 */
public final class FixtureHaiku implements ChatModel {

    private final AtomicLong calls = new AtomicLong();

    /** How many prompts this fixture has answered. */
    public long calls() {
        return calls.get();
    }

    @Override
    public ChatOptions getOptions() {
        return ToolCallingChatOptions.builder().build();
    }

    @Override
    public ChatResponse call(Prompt prompt) {
        calls.incrementAndGet();
        String text = prompt.getContents().toLowerCase(Locale.ROOT);
        return new ChatResponse(java.util.List.of(new Generation(new AssistantMessage(reply(text)))));
    }

    private static String reply(String text) {
        boolean retry = text.contains("feedback:");
        if (text.contains("charged twice") && !retry) {
            return "Thanks for reaching out. We will look into it and get back to you as soon as we can.";
        }
        if (text.contains("charged twice")) {
            return "I am sorry your card was charged twice for the same order. I have opened a refund review"
                    + " for the duplicate charge, and the billing team will confirm the refund and its timing"
                    + " with you directly.";
        }
        if (text.contains("webhook")) {
            return "I am sorry the webhook integration stopped firing after last night's update. I have opened"
                    + " a priority incident with the integrations team for your stuck orders, and I will send"
                    + " you their findings as soon as they confirm the cause.";
        }
        if (text.contains("third time") || text.contains("disputing")) {
            return "I am sorry this is the third time you have written and nobody has answered. I have flagged"
                    + " your account for a supervisor to review the disputed charge and to cancel the services"
                    + " you named today, and a person will contact you about both.";
        }
        return "Thank you for your message. I have passed it to the right team and will follow up with you.";
    }
}
