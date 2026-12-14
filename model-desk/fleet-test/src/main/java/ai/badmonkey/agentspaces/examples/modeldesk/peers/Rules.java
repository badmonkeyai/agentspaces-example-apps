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

import ai.badmonkey.agentspaces.api.space.Lease;
import ai.badmonkey.agentspaces.api.space.Space;
import ai.badmonkey.agentspaces.constraints.Constraint;
import ai.badmonkey.agentspaces.constraints.Vocabulary;
import ai.badmonkey.agentspaces.examples.modeldesk.wire.Desk;
import ai.badmonkey.agentspaces.runtime.FleetRuntime;

import java.time.Duration;
import java.util.List;
import java.util.Map;

/**
 * The rules issuer (PLAN.md, moment 3): publishes the {@value Desk#RULE_BOOK} book, signed by this peer. One precedence
 * unit: a {@code Refund} over the limit needs the named desk's bound approval (enforcement {@code gate, approval}).
 * Publishing a later version with another limit changes what needs a person, with no redeploy.
 */
public final class Rules {

    private Rules() {
    }

    /**
     * Publishes a version of the refunds book.
     *
     * @param peer    the issuer
     * @param version the version, newer than the last
     * @param limit   refunds over this many EUR need a person
     * @param deskId  the desk's full card id
     */
    public static void publish(FleetRuntime peer, long version, long limit, String deskId) {
        Space constraints = peer.context().group().space(Desk.CONSTRAINTS);
        String hash = "refunds-v" + version + "-" + limit;
        Vocabulary v = new Vocabulary(Vocabulary.VERSION, Desk.RULE_BOOK, version, hash, Map.of());
        constraints.write(v, Lease.of(Duration.ofDays(1)), v.tags());
        Constraint unit = new Constraint(Constraint.VERSION, Desk.RULE_BOOK, version, "refund-over-limit", Constraint.PRECEDENCE,
                "", List.of(), "Refund", List.of("amount>" + limit), 0, "", "field:caseId", List.of(Constraint.GATE, Constraint.APPROVAL),
                Map.of(), deskId);
        constraints.write(unit, Lease.of(Duration.ofDays(1)), unit.tags(hash));
        System.out.println("  [rules] published " + Desk.RULE_BOOK + " v" + version + ": refunds over " + limit + " EUR need "
                + deskId);
    }
}
