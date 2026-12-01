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
package ai.badmonkey.agentspaces.examples.council;

import ai.badmonkey.agentspaces.agent.annotation.AgentSpec;
import ai.badmonkey.agentspaces.agent.annotation.Ballot;
import ai.badmonkey.agentspaces.agent.annotation.SpaceRef;
import ai.badmonkey.agentspaces.api.space.Lease;
import ai.badmonkey.agentspaces.api.space.Space;
import ai.badmonkey.agentspaces.capabilities.vote.VoteCapability;
import ai.badmonkey.agentspaces.examples.council.Council.FloorSpeech;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.chat.messages.AssistantMessage;
import org.springframework.ai.chat.model.ChatModel;
import org.springframework.ai.chat.model.ChatResponse;
import org.springframework.ai.chat.model.Generation;
import org.springframework.ai.chat.prompt.ChatOptions;
import org.springframework.ai.chat.prompt.Prompt;
import org.springframework.ai.model.tool.ToolCallingChatOptions;

import java.time.Duration;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.concurrent.atomic.AtomicLong;

/**
 * The LLM senators: political archetypes, each a persona prompt over the fleet's model. They sit
 * on the Floor peer, which holds no key: {@code FleetChatModel} writes each prompt to the
 * {@code model-requests} space and the Speaker's peer, the one {@code ModelServer}, answers it
 * with Claude Haiku when {@code ANTHROPIC_API_KEY} is set and with {@link Fixture} otherwise.
 * The prompt asks for one floor sentence and a vote; the sentence goes to the floor, the vote
 * is the ballot. A senator whose model round trip fails votes by the whip's proxy rule and
 * says so, so the quorum never waits on a lost request.
 */
public final class Personas {

    private Personas() {
    }

    /** One archetype: the name on the floor, the agent name, the bio, and the system prompt. */
    public record Persona(String name, String agentName, String bio, String prompt, String proxyVote) {
    }

    /** The five archetypes, all on the Floor peer. */
    public static final List<Persona> PERSONAS = List.of(
            new Persona("The Firebrand", "the-firebrand", "A populist who hears the people in every motion and shouts back.",
                    "You are a populist firebrand senator. You speak for ordinary people against elites, in one vivid sentence.",
                    Council.AYE),
            new Persona("The Technocrat", "the-technocrat", "A cautious centrist who wants a study, a pilot, and then a second study.",
                    "You are a cautious centrist technocrat senator. You weigh costs and evidence and prefer incremental steps, in one measured sentence.",
                    Council.NAY),
            new Persona("The Orator", "the-orator", "An old-school filibusterer who has never used one word where nine would do.",
                    "You are a filibustering old-school orator senator. You speak grandly, with a classical flourish, in one long sentence.",
                    Council.AYE),
            new Persona("The Crusader", "the-crusader", "A single-issue senator; the issue is coffee, and everything is about coffee.",
                    "You are a single-issue crusader senator whose only issue is coffee. You relate every motion to coffee, in one sentence, and vote aye only when the motion helps coffee.",
                    Council.NAY),
            new Persona("The Flip-Flopper", "the-flip-flopper", "Poll-driven; has held every position on every motion, often during the same speech.",
                    "You are a poll-driven flip-flopper senator. You change your mind mid-sentence and land wherever you think the public is, in one sentence.",
                    Council.AYE));

    /** The instruction every persona prompt ends with: the shape the ballot parser expects. */
    public static final String FORMAT = "Answer in exactly two lines. Line one: SPEECH: followed by one sentence for the floor."
            + " Line two: VOTE: followed by aye or nay.";

    /** A persona senator: one model round trip per proposal, one line on the floor, one ballot. */
    @AgentSpec(name = "persona-senator", description = "A senator who votes in character through the fleet's model",
            goals = {"vote on motions", "speak on the floor"})
    public static final class Senator {

        @SpaceRef(Council.FLOOR)
        Space floor;

        private final Persona persona;
        private final ChatClient chat;

        public Senator(Persona persona, ChatClient chat) {
            this.persona = Objects.requireNonNull(persona, "persona");
            this.chat = Objects.requireNonNull(chat, "chat");
        }

        public Persona persona() {
            return persona;
        }

        @Ballot(space = Council.VOTES, prefix = Council.PREFIX, lease = "12h")
        public String vote(VoteCapability.Proposal proposal) {
            String motionId = Council.motionIdOf(proposal.proposalId());
            String speech;
            String option;
            try {
                String answer = chat.prompt()
                        .system(persona.prompt() + " " + FORMAT)
                        .user("The motion before the committee: " + proposal.question())
                        .call().content();
                speech = parse(answer, "SPEECH:");
                option = parse(answer, "VOTE:").toLowerCase(Locale.ROOT).contains(Council.NAY) ? Council.NAY : Council.AYE;
            } catch (RuntimeException e) {
                speech = "The senator was called away (" + e.getClass().getSimpleName() + "); the whip votes by proxy.";
                option = persona.proxyVote();
            }
            floor.write(new FloorSpeech(motionId, persona.name(), speech, option), Lease.of(Duration.ofHours(12)));
            return option;
        }

        private static String parse(String answer, String label) {
            for (String line : (answer == null ? "" : answer).split("\\R")) {
                String trimmed = line.trim();
                if (trimmed.regionMatches(true, 0, label, 0, label.length())) {
                    return trimmed.substring(label.length()).trim();
                }
            }
            return answer == null ? "" : answer.trim();
        }
    }

    /**
     * Claude Haiku's stand-in when no key is set: answers each persona prompt in the two-line
     * shape, in character, deterministically from the persona and the motion, so the fleet
     * model's whole path (request space, server, response) runs in every test and demo.
     */
    public static final class Fixture implements ChatModel {

        private final AtomicLong calls = new AtomicLong();

        /** How many prompts the fixture answered. */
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
            String text = prompt.getContents();
            String lower = text.toLowerCase(Locale.ROOT);
            Persona persona = PERSONAS.stream().filter(p -> lower.contains(p.prompt().toLowerCase(Locale.ROOT)
                    .substring(0, 20))).findFirst().orElse(PERSONAS.get(0));
            String motion = lower.substring(lower.indexOf("the motion before the committee:") + 32).trim();
            boolean aye = decide(persona, motion);
            String speech = switch (persona.agentName()) {
                case "the-firebrand" -> aye ? "The people have waited long enough for this, and I say give it to them!"
                        : "This is what the elites want, and the people deserve better!";
                case "the-technocrat" -> aye ? "The evidence is modest but favourable, so I can support a measured yes."
                        : "I would want a pilot and an evaluation before committing the committee to this.";
                case "the-orator" -> aye ? "As the ancients taught and as our forebears in this chamber would surely have agreed, I rise, at length, in favour."
                        : "It falls to me, as it fell to Cicero, to stand athwart this motion and say, with all respect, no.";
                case "the-crusader" -> aye ? "Finally, a motion that understands that nothing happens in this building before the coffee does: aye."
                        : "I have read this motion twice and it does nothing for coffee, so it does nothing for me.";
                default -> aye ? "I was against this, then the polling came in, and I am now firmly, warmly in favour."
                        : "I was for this until this morning's numbers, and I now find I was always against it.";
            };
            return new ChatResponse(List.of(new Generation(new AssistantMessage(
                    "SPEECH: " + speech + "\nVOTE: " + (aye ? Council.AYE : Council.NAY)))));
        }

        private static boolean decide(Persona persona, String motion) {
            return switch (persona.agentName()) {
                case "the-firebrand" -> motion.contains("people") || motion.contains("snack") || motion.contains("friday")
                        || motion.contains("email") || motion.contains("pizza") || motion.contains("cat");
                case "the-technocrat" -> motion.contains("disclose") || motion.contains("email") || motion.contains("typeface")
                        || motion.contains("coffee") || motion.contains("weather");
                case "the-orator" -> !motion.contains("email") && !motion.contains("adjourn") && !motion.contains("typeface");
                case "the-crusader" -> motion.contains("coffee") || motion.contains("snack");
                default -> motion.contains("nebraska") || motion.contains("pun") || motion.contains("cat") || motion.contains("coffee");
            };
        }
    }
}
