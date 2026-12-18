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
import ai.badmonkey.agentspaces.constraints.Constraint;
import ai.badmonkey.agentspaces.examples.modeldesk.wire.Desk;
import ai.badmonkey.agentspaces.runtime.FleetRuntime;
import ai.badmonkey.agentspaces.springai.agent.AgentInterrupt;
import ai.badmonkey.agentspaces.springai.agent.RoleDecisions;

import java.time.Duration;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

/**
 * A holder of the refund role (srad/springai-callback-updates.md §10.16, srad/warrants-parity.md §7.3): it reads the
 * questions waiting for the role and approves each one itself, with no desk, quorum or ballot. Its decision goes into
 * the rules' space under its own signature, and the gates admit the refund because it holds the role by the group's
 * warrants.
 */
public final class RoleApprover implements Decides {

    private final Set<String> seen = ConcurrentHashMap.newKeySet();
    private final Thread loop;
    private volatile boolean running = true;

    /**
     * @param holder         the peer the founder granted the role
     * @param wait           how long the person looks before deciding
     * @param beforeDeciding what the demo does while the person looks
     */
    public RoleApprover(FleetRuntime holder, Duration wait, Runnable beforeDeciding) {
        Space interrupts = holder.context().group().space(Desk.CHECKPOINTS);
        Space rules = holder.context().group().space(Desk.CONSTRAINTS);
        this.loop = Thread.ofVirtual().name("role-approver").start(() -> {
            while (running) {
                for (AgentInterrupt question : RoleDecisions.waiting(interrupts, Desk.REFUND_ROLE)) {
                    if (!seen.add(question.askId())) {
                        continue;
                    }
                    System.out.println("  [refund-lead] asked: " + question.question());
                    try {
                        Thread.sleep(wait.toMillis());
                        beforeDeciding.run();
                        RoleDecisions.decide(rules, question, "person:refund-lead", true, Map.of(), "receipt checked");
                        System.out.println("  [refund-lead] approved, as a holder of " + Desk.REFUND_ROLE);
                    } catch (InterruptedException e) {
                        return;
                    } catch (RuntimeException e) {
                        System.out.println("  [refund-lead] could not decide: " + e);
                    }
                }
                try {
                    Thread.sleep(200);
                } catch (InterruptedException e) {
                    return;
                }
            }
        });
    }

    @Override
    public String approver() {
        return Constraint.ROLE_PREFIX + Desk.REFUND_ROLE;
    }

    @Override
    public int askedCount() {
        return seen.size();
    }

    @Override
    public void close() {
        running = false;
        loop.interrupt();
    }
}
