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

import java.util.List;
import java.util.Locale;

/**
 * The committee's shared vocabulary: the group, its spaces, the proposal prefix, the two
 * options, the quorum, the entry records every peer and page exchanges, and the slate of
 * motions. The TypeScript pages name the records by their Java schema names
 * ({@code ai.badmonkey.agentspaces.examples.council.Council$Motion#v1} and so on).
 */
public final class Council {

    private Council() {
    }

    /** The group, as application.yml names it. */
    public static final String GROUP = "keeping-it-real";

    /** The founding every member and page joins by: the committee's invite code. */
    public static final String FOUNDING = "keeping-it-real-v1";

    /** Motions the Speaker puts to the committee. */
    public static final String MOTIONS = "motions";
    /** Floor speeches, one line per senator per motion. */
    public static final String FLOOR = "floor";
    /** Proposals, ballots, and decisions: the vote capability's space. */
    public static final String VOTES = "votes";
    /** Verdicts the Speaker gavels; the clerks' ordered log runs over this space. */
    public static final String DECISIONS = "decisions";
    /** The minutes: one entry per decision, written by whichever clerk took it, plus the archive receipts. */
    public static final String MINUTES = "minutes";
    /** The connector space the Archive's queries, invocations, and results flow through. */
    public static final String DATA = "data";
    /** The fleet model's request space. */
    public static final String MODEL_REQUESTS = "model-requests";

    /** The proposal id prefix the Speaker, the senators, and the gavel share. */
    public static final String PREFIX = "motion:";
    public static final String AYE = "aye";
    public static final String NAY = "nay";

    /**
     * The Java senators who cast a ballot: the four scripted senators on the Speaker's peer who
     * vote (The Fence abstains), The Contrarian on the Floor peer, and the five LLM personas on the
     * Floor peer. {@link Senators#SCRIPTED} and {@link Personas#PERSONAS} are the rosters; the
     * fleet test checks this constant against them.
     */
    public static final int JAVA_VOTERS = 10;

    /** The Citizen's seat: one browser senator, voting from a resident tab. */
    public static final int CITIZEN_SEATS = 1;

    /** Distinct voters that close a motion: every Java voter and the Citizen. */
    public static final int QUORUM = JAVA_VOTERS + CITIZEN_SEATS;

    /** A motion before the committee. */
    public record Motion(String motionId, String title, String text, String sponsor) {
    }

    /** One senator's line on the floor; {@code vote} is the option cast, or empty for an abstention. */
    public record FloorSpeech(String motionId, String senator, String text, String vote) {
    }

    /** The gavel: the Speaker's record of a closed decision. */
    public record Verdict(String motionId, String title, String winner, String tally) {
    }

    /** One clerk's minute of a verdict, taken through the ordered log exactly once. */
    public record Minute(String motionId, String title, String winner, String tally, String clerk, long commitIndex) {
    }

    /** The Parliamentarian's receipt: the precedent consulted and the Hansard sequence the Archive assigned. */
    public record ArchiveReceipt(String motionId, String invocationId, String precedent, String hansardSeq,
                                 String archivedBy) {
    }

    /** The motion id of a proposal id, or null when the proposal is not a motion. */
    public static String motionIdOf(String proposalId) {
        return proposalId != null && proposalId.startsWith(PREFIX) ? proposalId.substring(PREFIX.length()) : null;
    }

    /** The topic a motion falls under, for the precedents: the first keyword its text carries. */
    public static String topicOf(String text) {
        String lower = text.toLowerCase(Locale.ROOT);
        for (String topic : List.of("pizza", "email", "coffee", "meeting", "nebraska", "robot", "weather",
                "friday", "cat", "pun", "font", "snack")) {
            if (lower.contains(topic)) {
                return topic;
            }
        }
        return "general";
    }

    /** The slate: ten motions the session puts to the committee, in order. */
    public static List<Motion> slate() {
        return List.of(
                new Motion("m01", "Resolved: pineapple is a pizza topping",
                        "The committee affirms that pineapple, placed on a pizza, remains a topping and the pizza remains a pizza.",
                        "Ms Always"),
                new Motion("m02", "Resolved: every meeting that could have been an email is hereby an email",
                        "Any meeting whose agenda fits in three sentences shall be sent as those three sentences.",
                        "The Cautious Centrist"),
                new Motion("m03", "Resolved: the committee's coffee shall be strong enough to vote by itself",
                        "The coffee served in chambers shall be brewed to a strength at which it could, in principle, cast a ballot.",
                        "The Crusader"),
                new Motion("m04", "Resolved: Nebraska is the rightful home of the committee's summer retreat",
                        "The summer retreat shall be held in Nebraska, where the corn is tall and the agenda is short.",
                        "Senator Pork"),
                new Motion("m05", "Resolved: robots that write floor speeches must disclose it in the speech",
                        "A floor speech drafted by a language model shall say so in its first or last sentence.",
                        "The Technocrat"),
                new Motion("m06", "Resolved: a cat on the keyboard is a valid point of order",
                        "When a member's cat walks across the keyboard during a vote, the chair shall recognise the cat.",
                        "The Coin"),
                new Motion("m07", "Resolved: puns in the minutes are hereby permitted, sparingly",
                        "The clerks may record a pun in the minutes no more than once per session, and must note that it was intended.",
                        "The Orator"),
                new Motion("m08", "Resolved: the committee shall adjourn early on any Friday with good weather",
                        "On a Friday the weather service calls fair, the committee shall adjourn by noon and go outside.",
                        "The Flip-Flopper"),
                new Motion("m09", "Resolved: no motion shall be set in Comic Sans",
                        "The committee's documents shall use a typeface that does not make the clerks sigh; the font Comic Sans is named and excluded.",
                        "The Firebrand"),
                new Motion("m10", "Resolved: the snack budget is a matter of national importance",
                        "The snack line of the committee budget shall be debated with the seriousness reserved for matters of state.",
                        "The Contrarian"));
    }
}
