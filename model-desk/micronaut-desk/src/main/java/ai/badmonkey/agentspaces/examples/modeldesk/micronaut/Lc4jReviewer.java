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
import ai.badmonkey.agentspaces.examples.modeldesk.wire.Script;
import ai.badmonkey.agentspaces.langchain4j.model.FleetChatModel;
import ai.badmonkey.agentspaces.micronaut.SpaceAgent;
import com.fasterxml.jackson.databind.ObjectMapper;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * The LangChain4j reviewer, served on the fleet as {@value Desk#REVIEW_LC4J}: it asks the fleet's model
 * {@value Desk#REVIEWER_B} through LangChain4j's chat model over the model service.
 */
@SpaceAgent(name = "lc4j-reviewer", description = "Reviews whether a refund is fair", goals = {"review refunds"})
public class Lc4jReviewer {

    private static final ObjectMapper JSON = new ObjectMapper();
    private final FleetChatModel model;

    public Lc4jReviewer(FleetChatModel model) {
        this.model = model;
    }

    @SpaceTake(space = Desk.REVIEWS_LC4J, lease = "1m")
    public Review reviewLc4j(ReviewAsk ask) throws Exception {
        Map<String, Object> p = new LinkedHashMap<>();
        p.put("caseId", ask.caseId());
        p.put("order", ask.order());
        p.put("paid", ask.paid());
        return JSON.readValue(model.chat(Script.prompt("REVIEW", p)), Review.class);
    }
}
