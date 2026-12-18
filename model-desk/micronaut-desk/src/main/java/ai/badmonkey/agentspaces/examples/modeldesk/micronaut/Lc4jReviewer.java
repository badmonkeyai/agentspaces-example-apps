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

package ai.badmonkey.agentspaces.examples.modeldesk.micronaut;

import ai.badmonkey.agentspaces.agent.annotation.SpaceTake;
import ai.badmonkey.agentspaces.examples.modeldesk.wire.Desk;
import ai.badmonkey.agentspaces.examples.modeldesk.wire.Desk.Review;
import ai.badmonkey.agentspaces.examples.modeldesk.wire.Desk.ReviewAsk;
import ai.badmonkey.agentspaces.langchain4j.model.FleetChatModel;
import ai.badmonkey.agentspaces.micronaut.SpaceAgent;
import dev.langchain4j.service.AiServices;

/**
 * The LangChain4j reviewer, served on the fleet as {@value Desk#REVIEW_LC4J}: a LangChain4j AI service over the fleet's
 * model {@value Desk#REVIEWER_B}, reached through the model service like every other model call.
 */
@SpaceAgent(name = "lc4j-reviewer", description = "Reviews whether a refund is fair", goals = {"review refunds"})
public class Lc4jReviewer {

    /** The AI service: a question in, a {@link Review} out. */
    interface Reviewer {
        Review review(String question);
    }

    private final Reviewer reviewer;

    public Lc4jReviewer(FleetChatModel model) {
        this.reviewer = AiServices.create(Reviewer.class, model);
    }

    @SpaceTake(space = Desk.REVIEWS_LC4J, lease = "1m")
    public Review reviewLc4j(ReviewAsk ask) {
        return reviewer.review(ask.prompt());
    }
}
