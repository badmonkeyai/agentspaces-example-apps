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

package ai.badmonkey.agentspaces.examples.modeldesk.peers;

import ai.badmonkey.agentspaces.api.space.Space;
import ai.badmonkey.agentspaces.api.space.Template;
import ai.badmonkey.agentspaces.examples.modeldesk.wire.Desk.ToolRun;
import ai.badmonkey.agentspaces.springai.model.wire.ModelUsage;

import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * What the fleet's meters say, read from the {@code usage} space: one {@link ModelUsage} per model call (attributed to
 * the caller's run, {@code ModelRequest.run}) and one {@link ToolRun} per tool execution.
 */
public final class Ledger {

    /** A usage entry and its id. */
    public record UsageRow(String id, ModelUsage usage) {
    }

    private Ledger() {
    }

    public static List<UsageRow> usageEntries(Space usage) {
        return usage.readAllEntries(Template.of(ModelUsage.class), 10_000).stream()
                .map(e -> new UsageRow(e.entryId().toString(), e.value())).toList();
    }

    public static Set<String> usageIds(Space usage) {
        return usageEntries(usage).stream().map(UsageRow::id).collect(Collectors.toSet());
    }

    /** The executions of {@code tool} for a run. */
    public static List<ToolRun> toolRuns(Space usage, String run, String tool) {
        return usage.readAll(Template.of(ToolRun.class), 1_000).stream()
                .filter(t -> t.run().equals(run) && t.tool().equals(tool)).toList();
    }

    /** The model calls of a run. */
    public static List<ModelUsage> usageOf(Space usage, String run) {
        return usage.readAll(Template.of(ModelUsage.class), 1_000).stream().filter(u -> u.run().equals(run)).toList();
    }

    public static long tokens(List<ModelUsage> usage) {
        return usage.stream().mapToLong(ModelUsage::totalTokens).sum();
    }

    /** A step line's duration, from the control line's {@code steps <run>}: ended minus started, in ms. */
    public static long stepMillis(String stepLine) {
        java.util.regex.Matcher started = java.util.regex.Pattern.compile("\"started\":(\\d+)").matcher(stepLine);
        java.util.regex.Matcher ended = java.util.regex.Pattern.compile("\"ended\":(\\d+)").matcher(stepLine);
        if (!started.find() || !ended.find()) {
            throw new IllegalArgumentException("not a step line: " + stepLine);
        }
        return Long.parseLong(ended.group(1)) - Long.parseLong(started.group(1));
    }
}
