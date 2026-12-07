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
package ai.badmonkey.agentspaces.examples.interop.micronaut;

import ai.badmonkey.agentspaces.agent.annotation.SpaceTake;
import ai.badmonkey.agentspaces.examples.interop.wire.Desk;
import ai.badmonkey.agentspaces.examples.interop.wire.Desk.Draft;
import ai.badmonkey.agentspaces.examples.interop.wire.Desk.Verdict;
import ai.badmonkey.agentspaces.micronaut.FleetContext;
import ai.badmonkey.agentspaces.micronaut.SpaceAgent;
import clojure.java.api.Clojure;
import clojure.lang.IFn;

/**
 * The guardrail, written in Clojure ({@code src/main/clojure/interop/guard.clj}) and served on the fleet by this
 * Micronaut application: the desk in the other JVM calls it as {@code screen} like any other agent. The screening is
 * the Clojure function's; this class only hands it the draft and the session log.
 */
@SpaceAgent(name = "guardrail", description = "Screens a draft answer before the desk sends it", goals = {"screen answers"})
public class Guardrail {

    private final FleetContext fleet;
    private final IFn screen;

    public Guardrail(FleetContext fleet) {
        this.fleet = fleet;
        Clojure.var("clojure.core", "require").invoke(Clojure.read("interop.guard"));
        this.screen = Clojure.var("interop.guard", "screen");
    }

    @SpaceTake(space = Desk.GUARDRAIL, lease = "1m")
    public Verdict screen(Draft draft) {
        return (Verdict) screen.invoke(draft, fleet.group().space(Desk.CONVERSATIONS));
    }
}
