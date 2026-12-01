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
package ai.badmonkey.agentspaces.examples.rerank;

import ai.badmonkey.agentspaces.api.space.Lease;
import ai.badmonkey.agentspaces.api.space.Space;
import ai.badmonkey.agentspaces.api.space.Template;
import ai.badmonkey.agentspaces.guardrail.BuiltinProvider;
import ai.badmonkey.agentspaces.guardrail.GuardrailFinding;
import ai.badmonkey.agentspaces.guardrail.GuardrailPolicy;
import ai.badmonkey.agentspaces.guardrail.GuardrailProvider;
import ai.badmonkey.agentspaces.guardrail.Guardrails;
import dev.langchain4j.data.segment.TextSegment;
import dev.langchain4j.model.output.Response;
import dev.langchain4j.model.scoring.ScoringModel;

import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/**
 * The scorer peer's guard: every segment passes the fleet's guardrail policy
 * before the reranker sees it. A segment a check refuses or quarantines scores
 * 0.0 and is never sent to the model, so a planted instruction neither reaches
 * Gemini nor costs a token; a redacting check sends the redacted text. Each
 * finding is written to the {@code findings} space, where any peer can read it.
 *
 * <p>The policy is the newest {@link GuardrailPolicy} in the {@code policy}
 * space, read per batch: change it once and every scorer in the fleet applies
 * the new version on its next batch, with no redeploy.
 */
public final class GuardedScoringModel implements ScoringModel {

    private static final Duration CHECK_TIMEOUT = Duration.ofSeconds(2);
    private static final Duration FINDING_LEASE = Duration.ofMinutes(30);

    private final ScoringModel delegate;
    private final Space policies;
    private final Space findings;
    private final List<GuardrailProvider> providers = List.of(new BuiltinProvider());

    public GuardedScoringModel(ScoringModel delegate, Space policies, Space findings) {
        this.delegate = Objects.requireNonNull(delegate, "delegate");
        this.policies = Objects.requireNonNull(policies, "policies");
        this.findings = Objects.requireNonNull(findings, "findings");
    }

    @Override
    public Response<List<Double>> scoreAll(List<TextSegment> segments, String query) {
        GuardrailPolicy policy = newestPolicy();
        Double[] scores = new Double[segments.size()];
        List<TextSegment> passed = new ArrayList<>();
        List<Integer> positions = new ArrayList<>();
        for (int i = 0; i < segments.size(); i++) {
            TextSegment segment = segments.get(i);
            String subject = Objects.requireNonNullElse(segment.metadata().getString("doc"), "segment-" + i);
            Guardrails.Outcome outcome = Guardrails.apply(policy, GuardrailPolicy.GATEWAY, subject, segment.text(),
                    providers, CHECK_TIMEOUT, Instant.now());
            for (GuardrailFinding finding : outcome.findings()) {
                findings.write(finding, Lease.of(FINDING_LEASE));
            }
            if (outcome.stopped()) {
                scores[i] = 0.0;
            } else {
                passed.add(TextSegment.from(outcome.content(), segment.metadata()));
                positions.add(i);
            }
        }
        Response<List<Double>> scored = passed.isEmpty() ? Response.from(List.of())
                : delegate.scoreAll(passed, query);
        for (int i = 0; i < positions.size(); i++) {
            scores[positions.get(i)] = scored.content().get(i);
        }
        return Response.from(List.of(scores), scored.tokenUsage(), null,
                Map.of("screened", segments.size() - passed.size()));
    }

    private GuardrailPolicy newestPolicy() {
        return policies.readAll(Template.of(GuardrailPolicy.class), 64).stream()
                .max(Comparator.comparingLong(GuardrailPolicy::version))
                .orElse(null);
    }
}
