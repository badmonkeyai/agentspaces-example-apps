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
package ai.badmonkey.agentspaces.flagship.intake;

import ai.badmonkey.agentspaces.common.id.PeerId;
import ai.badmonkey.agentspaces.measure.Measure;
import ai.badmonkey.agentspaces.measure.Measurement;
import ai.badmonkey.agentspaces.measure.Wait;
import ai.badmonkey.agentspaces.peering.membership.GroupMembership;
import ai.badmonkey.agentspaces.peering.node.GroupRuntime;

import java.time.Duration;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.function.BooleanSupplier;
import java.util.function.Supplier;
import java.util.stream.Collectors;

/**
 * The fleet tests' measured waits (srad/feature-measurements.md, agentspaces-test-measure): each keeps the
 * poll interval the hand-written wait had, records how long it took under its metric id, and fails at its
 * ceiling, which is at least 30 s (the ceiling policy).
 */
final class FleetWaits {

    private static final Duration FLOOR = Duration.ofSeconds(30);

    private FleetWaits() {
    }

    /** Waits until the condition holds; returns true so a call site's assertion reads as before. */
    static boolean until(String metric, Duration ceiling, Duration poll, BooleanSupplier condition) {
        // fm: (a) ceiling as given, at least 30 s (policy)
        Measurement m = Measure.await(metric, atLeastFloor(ceiling), condition, Wait.with().poll(poll));
        print(metric, m);
        return true;
    }

    /** Waits until the probe returns a value, and returns it. */
    static <T> T value(String metric, Duration ceiling, Duration poll, Supplier<Optional<T>> probe) {
        // fm: (a) ceiling as given, at least 30 s (policy)
        long start = System.nanoTime();
        T value = Measure.awaitValue(metric, atLeastFloor(ceiling), probe, Wait.with().poll(poll));
        System.out.println("FLEET-MEASURE " + metric + " " + (System.nanoTime() - start) / 1_000_000 + " ms");
        return value;
    }

    /**
     * Waits until every peer's membership knows every other peer: the formation a fixed sleep before the first
     * write used to stand for. A write made earlier still arrives by anti-entropy; this keeps the first stage
     * of a test from paying for it.
     *
     * @param runtimes the peers' group runtimes
     * @param ids      the peers' ids, in the same order
     */
    static void formed(String metric, List<GroupRuntime> runtimes, List<PeerId> ids) {
        Measurement m = Measure.await(metric, Duration.ofSeconds(60), () -> {
            for (int i = 0; i < runtimes.size(); i++) {
                Set<PeerId> known = runtimes.get(i).membership().allMembers().stream()
                        .map(GroupMembership.Member::id).collect(Collectors.toSet());
                for (int j = 0; j < ids.size(); j++) {
                    if (j != i && !known.contains(ids.get(j))) {
                        return false;
                    }
                }
            }
            return true;
        }, Wait.with().poll(Duration.ofMillis(100)).diagnostics(() -> runtimes.stream()
                .map(r -> String.valueOf(r.membership().allMembers().size())).collect(Collectors.joining(",",
                        "members known per peer [", "] of " + (ids.size() - 1)))));
        print(metric, m);
    }

    private static Duration atLeastFloor(Duration ceiling) {
        return ceiling.compareTo(FLOOR) < 0 ? FLOOR : ceiling;
    }

    private static void print(String metric, Measurement m) {
        System.out.println("FLEET-MEASURE " + metric + " " + Math.round(m.value()) + " ms");
    }
}
