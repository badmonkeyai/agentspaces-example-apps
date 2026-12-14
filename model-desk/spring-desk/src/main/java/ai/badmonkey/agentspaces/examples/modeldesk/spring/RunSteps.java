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

import ai.badmonkey.agentspaces.springai.agent.AgentStepContext;
import io.micrometer.observation.Observation;
import io.micrometer.observation.ObservationHandler;

import java.util.List;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;

/**
 * The run tree, as the desk's served runs report it (moment 2): every node, model call and tool call of a run is an
 * {@code agentspaces.agent.step} observation with the step's graph path. This keeps them, so the control line's
 * {@code steps <run>} can show which review branches ran, which finished, and when.
 */
public final class RunSteps implements ObservationHandler<AgentStepContext> {

    /** One step: when it started and ended (epoch millis; 0 while running) and whether it failed. */
    public static final class Step {
        final String kind;
        final String name;
        final String path;
        final long started = System.currentTimeMillis();
        volatile long ended;
        volatile String error = "";

        Step(String kind, String name, String path) {
            this.kind = kind;
            this.name = name;
            this.path = path;
        }

        @Override
        public String toString() {
            return "{\"kind\":\"" + kind + "\",\"step\":\"" + name + "\",\"path\":\"" + path + "\",\"started\":" + started
                    + ",\"ended\":" + ended + ",\"error\":\"" + error.replace("\"", "'") + "\"}";
        }
    }

    private static final String STEP = RunSteps.class.getName() + ".step";
    private final ConcurrentHashMap<String, List<Step>> runs = new ConcurrentHashMap<>();

    @Override
    public boolean supportsContext(Observation.Context context) {
        return context instanceof AgentStepContext;
    }

    @Override
    public void onStart(AgentStepContext context) {
        var path = context.getHighCardinalityKeyValue("agentspaces.step.path");
        Step step = new Step(context.kind(), context.step(), path == null ? "" : path.getValue());
        context.put(STEP, step);
        runs.computeIfAbsent(context.runId(), r -> new CopyOnWriteArrayList<>()).add(step);
    }

    @Override
    public void onError(AgentStepContext context) {
        Step step = context.get(STEP);
        if (step != null && context.getError() != null) {
            step.error = context.getError().getClass().getSimpleName();
        }
    }

    @Override
    public void onStop(AgentStepContext context) {
        Step step = context.get(STEP);
        if (step != null) {
            step.ended = System.currentTimeMillis();
        }
    }

    /** The steps of one run, in the order they started. */
    public List<Step> of(String run) {
        return List.copyOf(runs.getOrDefault(run, List.of()));
    }
}
