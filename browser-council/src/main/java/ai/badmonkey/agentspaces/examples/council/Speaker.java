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
import ai.badmonkey.agentspaces.agent.annotation.OnDecision;
import ai.badmonkey.agentspaces.agent.annotation.Propose;
import ai.badmonkey.agentspaces.agent.annotation.SpaceRef;
import ai.badmonkey.agentspaces.api.space.Lease;
import ai.badmonkey.agentspaces.api.space.Space;
import ai.badmonkey.agentspaces.api.space.Template;
import ai.badmonkey.agentspaces.capabilities.vote.VoteCapability;
import ai.badmonkey.agentspaces.examples.council.Council.FloorSpeech;
import ai.badmonkey.agentspaces.examples.council.Council.Motion;
import ai.badmonkey.agentspaces.examples.council.Council.Verdict;

import java.time.Duration;
import java.util.Map;
import java.util.TreeMap;

import static ai.badmonkey.agentspaces.api.space.Matchers.eq;

/**
 * The Speaker: {@code @Propose} turns each {@link Motion} into a vote with a fixed shape (aye or
 * nay, the committee's quorum) over the fleet's vote capability; {@code @OnDecision} brings the
 * gavel down once the quorum of distinct senators has voted, writing the {@link Verdict} the
 * clerks' ordered log then takes. One Speaker, one gavel per motion.
 */
@AgentSpec(name = "speaker", description = "Puts each motion to the committee and brings the gavel down",
        goals = {"open votes", "record decisions"})
public final class Speaker {

    @SpaceRef(Council.FLOOR)
    Space floor;

    @SpaceRef(Council.MOTIONS)
    Space motions;

    @Propose(space = Council.MOTIONS, vote = Council.VOTES, prefix = Council.PREFIX, key = "motionId",
            options = {Council.AYE, Council.NAY}, quorum = Council.QUORUM, lease = "12h", subscriptionLease = "12h")
    public String open(Motion motion) {
        floor.write(new FloorSpeech(motion.motionId(), "The Speaker",
                "The committee will come to order. The question is: " + motion.title() + ".", ""),
                Lease.of(Duration.ofHours(12)));
        return motion.title() + ". " + motion.text();
    }

    @OnDecision(space = Council.VOTES, prefix = Council.PREFIX, resultSpace = Council.DECISIONS, resultLease = "24h")
    public Verdict gavel(VoteCapability.Decision decision) {
        String motionId = Council.motionIdOf(decision.proposalId());
        String title = motions.read(Template.of(Motion.class).where("motionId", eq(motionId)))
                .map(Motion::title).orElse(motionId);
        Map<String, Integer> ordered = new TreeMap<>(decision.tally());
        StringBuilder tally = new StringBuilder();
        ordered.forEach((option, count) -> tally.append(tally.isEmpty() ? "" : ", ").append(option).append(' ').append(count));
        floor.write(new FloorSpeech(motionId, "The Speaker", "The " + (Council.AYE.equals(decision.winner()) ? "ayes" : "nays")
                + " have it: " + tally + ".", ""), Lease.of(Duration.ofHours(12)));
        return new Verdict(motionId, title, decision.winner(), tally.toString());
    }
}
