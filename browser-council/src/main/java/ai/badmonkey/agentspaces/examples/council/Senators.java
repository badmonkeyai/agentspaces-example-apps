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
import ai.badmonkey.agentspaces.api.space.Template;
import ai.badmonkey.agentspaces.capabilities.vote.VoteCapability;
import ai.badmonkey.agentspaces.examples.council.Council.FloorSpeech;

import java.time.Duration;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Random;
import java.util.function.BiFunction;

import static ai.badmonkey.agentspaces.api.space.Matchers.eq;

/**
 * The scripted senators: one class, several seats. Each seat is a {@link Rule} (a name, a one-line
 * bio, and how it votes) bound under its own agent name, so every ballot is signed by its own
 * subordinate key and counted as its own voter. They run with no keys, on any peer.
 */
public final class Senators {

    private Senators() {
    }

    /** What a scripted senator decides from: the question put, and the ballots cast so far. */
    public record Floor(String motionId, String question, Map<String, Integer> ballotsSoFar) {
    }

    /** A senator's vote: the option, or null to abstain, with the line said on the floor. */
    public record Vote(String option, String line) {
        public static Vote aye(String line) {
            return new Vote(Council.AYE, line);
        }

        public static Vote nay(String line) {
            return new Vote(Council.NAY, line);
        }

        public static Vote abstain(String line) {
            return new Vote(null, line);
        }
    }

    /** One seat: the senator's name, bio, home peer, and rule. */
    public record Rule(String name, String agentName, String bio, String peer, boolean votes,
                       BiFunction<Floor, Random, Vote> decide) {
    }

    /** The scripted roster, with the peer each sits on. */
    public static final List<Rule> SCRIPTED = List.of(
            new Rule("Mr Never", "mr-never", "Has voted nay since the committee was founded, on principle and on everything.",
                    CouncilFleet.SPEAKER, true,
                    (floor, random) -> Vote.nay("No. Next.")),
            new Rule("Ms Always", "ms-always", "Believes every motion deserves a chance, and gives it one.",
                    CouncilFleet.SPEAKER, true,
                    (floor, random) -> Vote.aye("I am delighted to support this, as I support all things.")),
            new Rule("The Coin", "the-coin", "Decides by a seeded coin; insists the coin is wise.",
                    CouncilFleet.SPEAKER, true,
                    (floor, random) -> random.nextBoolean()
                            ? Vote.aye("The coin says aye, and the coin has never been wrong.")
                            : Vote.nay("The coin says nay. Take it up with the coin.")),
            new Rule("Senator Pork", "senator-pork", "Votes aye on any motion that mentions Nebraska, and on nothing else.",
                    CouncilFleet.SPEAKER, true,
                    (floor, random) -> floor.question().toLowerCase(Locale.ROOT).contains("nebraska")
                            ? Vote.aye("At last, a motion for the good people of Nebraska. Aye, and proudly.")
                            : Vote.nay("I see nothing in this for Nebraska. Nay.")),
            new Rule("The Fence", "the-fence", "Has never come down on either side, and sees no reason to start now.",
                    CouncilFleet.SPEAKER, false,
                    (floor, random) -> Vote.abstain("I can see merit on both sides, and I shall sit on neither.")),
            new Rule("The Contrarian", "the-contrarian", "Votes against whatever is winning; when nothing is winning, against that too.",
                    CouncilFleet.FLOOR, true,
                    (floor, random) -> {
                        int aye = floor.ballotsSoFar().getOrDefault(Council.AYE, 0);
                        int nay = floor.ballotsSoFar().getOrDefault(Council.NAY, 0);
                        return aye > nay ? Vote.nay("The ayes are ahead, which is reason enough: nay.")
                                : Vote.aye("The nays have it so far, so I shall not: aye.");
                    }));

    /** The scripted senators who sit on a peer. */
    public static List<Rule> on(String peer) {
        return SCRIPTED.stream().filter(rule -> rule.peer().equals(peer)).toList();
    }

    /**
     * A scripted senator: one {@code @Ballot} per proposal, a line on the floor, the option returned
     * (null abstains). Bound with {@code group.bind(senator, rule.agentName())}.
     */
    @AgentSpec(name = "scripted-senator", description = "A senator who votes by a fixed rule",
            goals = {"vote on motions", "speak on the floor"})
    public static final class Scripted {

        @SpaceRef(Council.FLOOR)
        Space floor;

        @SpaceRef(Council.VOTES)
        Space votes;

        private final Rule rule;
        private final Random random;

        public Scripted(Rule rule, long seed) {
            this.rule = Objects.requireNonNull(rule, "rule");
            this.random = new Random(seed);
        }

        public Rule rule() {
            return rule;
        }

        @Ballot(space = Council.VOTES, prefix = Council.PREFIX, lease = "12h")
        public String vote(VoteCapability.Proposal proposal) {
            String motionId = Council.motionIdOf(proposal.proposalId());
            Map<String, Integer> soFar = new HashMap<>();
            for (VoteCapability.Ballot ballot : votes.readAll(Template.of(VoteCapability.Ballot.class)
                    .where("proposalId", eq(proposal.proposalId())), 1000)) {
                soFar.merge(ballot.option(), 1, Integer::sum);
            }
            Vote vote;
            synchronized (random) {
                vote = rule.decide().apply(new Floor(motionId, proposal.question(), soFar), random);
            }
            floor.write(new FloorSpeech(motionId, rule.name(), vote.line(), vote.option() == null ? "" : vote.option()),
                    Lease.of(Duration.ofHours(12)));
            return vote.option();
        }
    }
}
