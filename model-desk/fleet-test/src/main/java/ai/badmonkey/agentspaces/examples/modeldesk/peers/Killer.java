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

import java.time.Duration;
import java.time.Instant;
import java.util.Optional;
import java.util.concurrent.CompletableFuture;
import java.util.function.Predicate;

/**
 * The killer (PLAN.md, moment 1): a spoiler peer that watches a space for one entry and then kills a process by PID
 * with SIGKILL ({@code kill -9}). The kill lands at a boundary the entry names, not at a random moment.
 */
public final class Killer<T> implements AutoCloseable {

    /** What the killer saw and when it killed. */
    public record Kill(Object seen, Instant at, long nanos) {
    }

    private final CompletableFuture<Kill> killed = new CompletableFuture<>();
    private volatile boolean running = true;
    private final Thread loop;

    /**
     * Watches {@code space} for an entry of {@code type} matching {@code when}, then kills {@code pid}.
     */
    public Killer(Space space, Class<T> type, Predicate<T> when, long pid) {
        this.loop = Thread.ofVirtual().name("killer").start(() -> {
            while (running) {
                Optional<T> seen = space.readAll(Template.of(type), 1_000).stream().filter(when).findFirst();
                if (seen.isPresent()) {
                    ProcessHandle.of(pid).ifPresent(ProcessHandle::destroyForcibly); // SIGKILL
                    Instant at = Instant.now();
                    System.out.println("  [killer] kill -9 " + pid + " on " + seen.get());
                    killed.complete(new Kill(seen.get(), at, System.nanoTime()));
                    return;
                }
                try {
                    Thread.sleep(20);
                } catch (InterruptedException e) {
                    return;
                }
            }
        });
    }

    /** The kill, once it happened. */
    public Kill awaitKill(Duration within) throws Exception {
        return killed.get(within.toMillis(), java.util.concurrent.TimeUnit.MILLISECONDS);
    }

    @Override
    public void close() {
        running = false;
        loop.interrupt();
    }
}
