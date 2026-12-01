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
import ai.badmonkey.agentspaces.agent.annotation.SpaceReduce;
import ai.badmonkey.agentspaces.examples.jev.Support.DepartmentQuality;
import ai.badmonkey.agentspaces.examples.jev.Support.QualitySample;

/**
 * The running quality score per department, as a reduce whose accumulator is itself an
 * entry in the ledger. Each {@link QualitySample} the judge writes is folded into the
 * department's {@link DepartmentQuality} in one atomic step, so a sample is never counted
 * twice, and the current score is readable by any peer with a plain read.
 */
@AgentSpec(name = "quality", description = "Keeps the running pass rate and mean frustration per department",
        goals = {"score departments"})
public final class Quality {

    /** The reduce's name, which tags the accumulator in the ledger. */
    public static final String NAME = "department-quality";

    @SpaceReduce(space = Support.VERDICTS, name = NAME, key = "department", lease = "30s", accumulatorLease = "7d")
    public DepartmentQuality score(DepartmentQuality current, QualitySample sample) {
        DepartmentQuality so_far = current == null ? new DepartmentQuality(sample.department(), 0, 0, 0.0) : current;
        return new DepartmentQuality(so_far.department(), so_far.judged() + 1,
                so_far.passed() + (sample.passed() ? 1 : 0), so_far.frustrationSum() + sample.frustration());
    }
}
