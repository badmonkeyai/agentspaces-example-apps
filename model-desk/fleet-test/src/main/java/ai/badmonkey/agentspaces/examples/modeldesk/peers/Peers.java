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

import ai.badmonkey.agentspaces.examples.modeldesk.wire.Desk;
import ai.badmonkey.agentspaces.runtime.FleetRuntime;
import ai.badmonkey.agentspaces.runtime.PropertiesLoader;

import java.time.Duration;
import java.util.HashMap;
import java.util.Map;
import java.util.function.BooleanSupplier;

/** A plain peer of the desk's group, framework-free: the customer, the approver, the rules issuer, the slow reviewer. */
public final class Peers {

    private Peers() {
    }

    /** A plain peer on {@code port} (0 for any), seeded at {@code seedPort}. */
    public static FleetRuntime start(int port, int seedPort) {
        Map<String, Object> p = new HashMap<>();
        p.put("agentspaces.security.profile", "dev-local");
        p.put("agentspaces.bind", "127.0.0.1:" + port);
        p.put("agentspaces.groups[0].name", Desk.GROUP);
        p.put("agentspaces.groups[0].founding", Desk.FOUNDING);
        p.put("agentspaces.groups[0].seeds[0]", "127.0.0.1:" + seedPort);
        for (int i = 0; i < Desk.SPACES.size(); i++) {
            p.put("agentspaces.groups[0].spaces[" + i + "].name", Desk.SPACES.get(i));
        }
        return FleetRuntime.start(PropertiesLoader.flat(p));
    }

    /**
     * A plain peer of the warranted group (srad/warrants-parity.md §7.3), as {@code identity}. The founder's own peer sets
     * the open posture in the first role book: the desk's workers take entries other peers wrote.
     */
    public static FleetRuntime start(int port, int seedPort, Warranted group, ai.badmonkey.agentspaces.identity.PeerIdentity identity) {
        Map<String, Object> p = new HashMap<>();
        p.put("agentspaces.security.profile", "dev-local");
        p.put("agentspaces.bind", "127.0.0.1:" + port);
        p.put("agentspaces.groups[0].name", Desk.GROUP);
        p.put("agentspaces.groups[0].founding-document", group.document());
        p.put("agentspaces.groups[0].authz.mode", "warrants");
        p.put("agentspaces.groups[0].authz.default-posture", "open");
        if (seedPort > 0) {
            p.put("agentspaces.groups[0].seeds[0]", "127.0.0.1:" + seedPort);
        }
        for (int i = 0; i < Desk.SPACES.size(); i++) {
            p.put("agentspaces.groups[0].spaces[" + i + "].name", Desk.SPACES.get(i));
        }
        return FleetRuntime.builder(PropertiesLoader.flat(p)).identity(identity).start();
    }

    /** Waits for a condition, or fails naming it. */
    public static void await(BooleanSupplier condition, Duration within, String what) throws InterruptedException {
        long deadline = System.nanoTime() + within.toNanos();
        while (!condition.getAsBoolean()) {
            if (System.nanoTime() > deadline) {
                throw new IllegalStateException(what + ": not within " + within);
            }
            Thread.sleep(100);
        }
    }
}
