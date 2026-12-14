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

package ai.badmonkey.agentspaces.examples.modeldesk.spring;

import ai.badmonkey.agentspaces.examples.modeldesk.wire.Desk;
import ai.badmonkey.agentspaces.examples.modeldesk.wire.Desk.Review;
import ai.badmonkey.agentspaces.examples.modeldesk.wire.Desk.ReviewAsk;
import ai.badmonkey.agentspaces.examples.modeldesk.wire.Script;
import ai.badmonkey.agentspaces.springai.model.FleetChatOptions;
import org.springframework.ai.agent.AbstractAgent;
import org.springframework.ai.agent.ExecutionContext;
import org.springframework.ai.agent.ExecutionPipeline;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.core.ParameterizedTypeReference;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * The Spring reviewer, a Spring AI Agent served on the fleet as {@value Desk#REVIEW_SPRING}: it asks the fleet's model
 * {@value Desk#REVIEWER_A} whether a refund is fair, through the fleet's chat model, so the review is model work on the
 * model service like the desk's.
 */
public final class SpringReviewer extends AbstractAgent<ReviewAsk, Review> {

    private final ChatClient chat;

    public SpringReviewer(ChatClient chat) {
        super(Desk.REVIEW_SPRING, "Reviews whether a refund is fair", ParameterizedTypeReference.forType(ReviewAsk.class),
                ParameterizedTypeReference.forType(Review.class), Map.of(), ExecutionPipeline.builder().build());
        this.chat = chat;
    }

    @Override
    protected Review execute(ReviewAsk ask, ExecutionContext context) {
        Map<String, Object> p = new LinkedHashMap<>();
        p.put("caseId", ask.caseId());
        p.put("order", ask.order());
        p.put("paid", ask.paid());
        return chat.prompt().user(Script.prompt("REVIEW", p))
                .options(FleetChatOptions.builder().model(Desk.REVIEWER_A)).call().entity(Review.class);
    }
}
