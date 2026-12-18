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

package ai.badmonkey.agentspaces.examples.modeldesk.micronaut;

import ai.badmonkey.agentspaces.agent.TakeContext;
import ai.badmonkey.agentspaces.agent.annotation.SpaceTake;
import ai.badmonkey.agentspaces.agent.remote.RemoteActions;
import ai.badmonkey.agentspaces.api.space.Lease;
import ai.badmonkey.agentspaces.api.space.Space;
import ai.badmonkey.agentspaces.examples.modeldesk.wire.Desk;
import ai.badmonkey.agentspaces.examples.modeldesk.wire.Desk.IssueRefund;
import ai.badmonkey.agentspaces.examples.modeldesk.wire.Desk.LookupOrder;
import ai.badmonkey.agentspaces.examples.modeldesk.wire.Desk.OpenTicket;
import ai.badmonkey.agentspaces.examples.modeldesk.wire.Desk.OrderFacts;
import ai.badmonkey.agentspaces.examples.modeldesk.wire.Desk.Refund;
import ai.badmonkey.agentspaces.examples.modeldesk.wire.Desk.Ticket;
import ai.badmonkey.agentspaces.examples.modeldesk.wire.Desk.ToolRun;
import ai.badmonkey.agentspaces.examples.modeldesk.wire.Desk.ToolStarted;
import ai.badmonkey.agentspaces.micronaut.FleetContext;
import ai.badmonkey.agentspaces.micronaut.SpaceAgent;
import clojure.java.api.Clojure;
import clojure.lang.IFn;

import java.time.Duration;
import java.util.function.Supplier;

/**
 * The desk's tools, written in Clojure ({@code src/main/clojure/modeldesk/tools.clj}) and served on the fleet as card
 * actions: the desk calls them by their action names. {@code issueRefund}'s result is a {@link Refund}, which the rule
 * gate on this peer judges before it is written (the refund rule, the required book, the bound approval).
 *
 * <p>Each call carries its run and graph path in its correlation tag ({@code <run>/<path>/<attempt>}). The tools write
 * them into the {@code usage} space as a meter: {@link ToolStarted} when a tool starts (what the killer watches in
 * {@code --kill-inside-tool}) and {@link ToolRun} when it has run. A desk killed while a tool works does not call it
 * again: the resumed step reuses the answer the tool wrote (SCU-S-10), and the meter shows one run.
 */
@SpaceAgent(name = "tools", description = "The refund desk's tools: orders, tickets and refunds", goals = {"serve the desk"})
public class Tools {

    private final IFn lookup;
    private final IFn ticket;
    private final IFn refund;
    private final Space usage;
    /** A spoiler setting for {@code --kill-inside-tool}: the tool that holds after it starts, and for how long. */
    private final String holdTool = System.getProperty("modeldesk.hold-tool", "");
    private final Duration hold = Duration.parse(System.getProperty("modeldesk.hold", "PT5S"));

    public Tools(FleetContext fleet) {
        Clojure.var("clojure.core", "require").invoke(Clojure.read("modeldesk.tools"));
        this.lookup = Clojure.var("modeldesk.tools", "lookup-order");
        this.ticket = Clojure.var("modeldesk.tools", "open-ticket");
        this.refund = Clojure.var("modeldesk.tools", "issue-refund");
        this.usage = fleet.group().space(Desk.USAGE);
    }

    @SpaceTake(space = Desk.TOOLS, lease = "1m")
    public OrderFacts lookupOrder(LookupOrder ask) {
        return metered(Desk.LOOKUP_ORDER, ask.caseId(), () -> (OrderFacts) lookup.invoke(ask));
    }

    @SpaceTake(space = Desk.TOOLS, lease = "1m")
    public Ticket openTicket(OpenTicket ask) {
        return metered(Desk.OPEN_TICKET, ask.caseId(), () -> (Ticket) ticket.invoke(ask));
    }

    @SpaceTake(space = Desk.TOOLS, lease = "1m")
    public Refund issueRefund(IssueRefund ask) {
        return metered(Desk.ISSUE_REFUND, ask.caseId(), () -> (Refund) refund.invoke(ask));
    }

    private <T> T metered(String tool, String caseId, Supplier<T> work) {
        // <run>/<path>/<attempt>, where the run id has no slash and the path may
        String correlation = TakeContext.current()
                .map(t -> t.taken().tags().getOrDefault(RemoteActions.CORRELATION_TAG, "")).orElse("");
        int first = correlation.indexOf('/');
        int last = correlation.lastIndexOf('/');
        String run = first > 0 ? correlation.substring(0, first) : correlation;
        String path = last > first ? correlation.substring(first + 1, last).replaceAll("/+$", "") : "";
        String attempt = last > 0 ? correlation.substring(last + 1) : "";
        usage.write(new ToolStarted(tool, caseId, run, path, attempt), Lease.of(Duration.ofHours(1)));
        if (tool.equals(holdTool)) {
            try {
                Thread.sleep(hold.toMillis());
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                throw new IllegalStateException(e);
            }
        }
        T result = work.get();
        usage.write(new ToolRun(tool, caseId, run, path, attempt), Lease.of(Duration.ofHours(1)));
        return result;
    }
}
