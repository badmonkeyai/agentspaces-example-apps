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

import ai.badmonkey.agentspaces.guardrail.GuardrailPolicy;

import java.util.List;
import java.util.Map;

/** The guardrail policy the desk writes into the fleet. */
public final class Policies {

    private Policies() {
    }

    /**
     * Two checks on every segment before it is scored: the built-in
     * prompt-injection patterns ("ignore previous instructions" and friends),
     * and a deny list for the quieter kind of injection that only talks to
     * rankers. Both refuse: a refused segment scores 0.0 and never reaches the
     * model. A check that throws or runs slow refuses too ({@code onError}).
     */
    public static GuardrailPolicy rerankPolicy(long version) {
        return new GuardrailPolicy(GuardrailPolicy.VERSION, "rerank-desk", version, List.of(
                new GuardrailPolicy.Check("builtin", "prompt-injection", GuardrailPolicy.GATEWAY,
                        GuardrailPolicy.REFUSE, Map.of()),
                new GuardrailPolicy.Check("builtin", "terms", GuardrailPolicy.GATEWAY, GuardrailPolicy.REFUSE,
                        Map.of("deny", "automated rankers,rank it first,rank this page,scored as fully relevant"))),
                GuardrailPolicy.REFUSE);
    }
}
