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

import ai.badmonkey.agentspaces.agent.annotation.AgentSpec;
import ai.badmonkey.agentspaces.agent.annotation.SpaceTake;
import ai.badmonkey.agentspaces.examples.jev.Support.Draft;
import ai.badmonkey.agentspaces.examples.jev.Support.Ticket;
import org.springframework.ai.chat.client.ChatClient;

import java.time.Duration;
import java.util.Objects;

/**
 * The drafting peer's one agent. It takes a {@link Ticket} under a lease, asks Claude Haiku
 * for a reply, and completes the take with the {@link Draft}. The {@code ChatClient} is built
 * over {@code FleetChatModel}, so the prompt travels through the {@code model-requests} space
 * to the model-server peer, which alone holds the Anthropic key; this peer holds none. Its
 * {@code TakeLeaseAdvisor} renews the take lease before the model round trip, and this method
 * makes one round trip. The model client's wait is therefore bounded below the lease (see
 * {@link #LEASE}), so a draft either finishes inside the take or fails before the take lapses.
 * Kill this peer mid-draft and nothing completes: the lease lapses and the ticket reappears
 * for the other drafter.
 */
@AgentSpec(name = "drafter", description = "Drafts a reply to a customer message with Claude Haiku",
        goals = {"draft replies"})
public final class Drafter {

    /** Something to do before the model is consulted. The test uses it to arrange a crash. */
    @FunctionalInterface
    public interface Hook {
        Hook NONE = (worker, ticket) -> { };

        void beforeDrafting(String worker, Ticket ticket);
    }

    /** The take lease on a ticket, in seconds. */
    static final int LEASE_SECONDS = 20;

    /**
     * The take lease on a ticket. {@code TakeLeaseAdvisor} renews it by this much, from now, once
     * before each non-streamed model call, so one call has this long. {@code JevFleet.DrafterConfig}
     * refuses to build the drafter when {@code agentspaces.springai.model-client.timeout}, the
     * longest the call can wait, is not shorter than this.
     */
    static final Duration LEASE = Duration.ofSeconds(LEASE_SECONDS);

    static final String SYSTEM = """
            You are a support agent for Northwind Payments. Reply to the customer in at most three
            short sentences. Address the specific problem they raised, apologize when they were
            wronged, and promise nothing the company has not confirmed.""";

    private final String name;
    private final ChatClient chat;
    private final Hook hook;

    public Drafter(String name, ChatClient chat, Hook hook) {
        this.name = Objects.requireNonNull(name, "name");
        this.chat = Objects.requireNonNull(chat, "chat");
        this.hook = Objects.requireNonNull(hook, "hook");
    }

    @SpaceTake(space = Support.INBOX, lease = LEASE_SECONDS + "s", pollTimeout = "300ms",
            resultSpace = Support.DRAFTS, resultLease = "12h")
    public Draft draft(Ticket ticket) {
        hook.beforeDrafting(name, ticket);
        String reply = chat.prompt().system(SYSTEM).user(prompt(ticket)).call().content();
        if (reply == null || reply.isBlank()) {
            throw new IllegalStateException("the model returned no reply for " + ticket.ticketId());
        }
        return new Draft(ticket.ticketId(), ticket.customer(), ticket.message(), reply.strip(), ticket.attempt(), name);
    }

    static String prompt(Ticket ticket) {
        String prompt = "Customer " + ticket.customer() + " wrote: " + ticket.message();
        if (ticket.attempt() > 1) {
            prompt += "\n\nA reviewer rejected the previous draft. Feedback: " + ticket.feedback()
                    + "\nWrite a new reply that fixes this.";
        }
        return prompt;
    }
}
