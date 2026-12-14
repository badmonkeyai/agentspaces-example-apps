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
import ai.badmonkey.agentspaces.examples.modeldesk.wire.Desk.Ask;
import ai.badmonkey.agentspaces.examples.modeldesk.wire.Desk.Reply;
import ai.badmonkey.agentspaces.runtime.FleetRuntime;
import ai.badmonkey.agentspaces.springai.agent.FleetAgents;
import ai.badmonkey.agentspaces.springai.agent.FleetCallEvent;
import io.spring.streamsource.Source;
import org.springframework.ai.agent.AgentEvent;
import org.springframework.ai.agent.AgentRun;
import org.springframework.ai.agent.RunEvent;

import java.time.Duration;

/**
 * The customer: a plain peer that asks the desk as a Spring AI Agent fleet agent and follows the call through the run's
 * events until the reply.
 */
public final class Customer {

    /** The desk's reply, and the run that answered it: {@code model-desk:<the ask's entry id>} on every replica. */
    public record Answered(Reply reply, String run) {
    }

    private Customer() {
    }

    /** Asks the desk one case and returns its reply. */
    public static Answered ask(FleetRuntime peer, Ask ask, Duration within) throws Exception {
        FleetAgents agents = FleetAgents.over(peer.context().group(), peer.identity().peerId()).timeout(within);
        Peers.await(() -> !agents.producing(Reply.class).isEmpty(), Duration.ofSeconds(60), "the desk's card");
        Reply reply = null;
        String run = "";
        try (AgentRun<Reply> call = agents.agent(Desk.SERVING, Ask.class, Reply.class).run(ask)) {
            Source<AgentEvent> events = call.events();
            while (events.receiveNext()) {
                switch (events.next()) {
                    case FleetCallEvent written when written.kind() == FleetCallEvent.Kind.WRITTEN ->
                            run = Desk.SERVING + ":" + written.entryId();
                    case RunEvent.RunCompletedEvent done -> reply = (Reply) done.output();
                    case RunEvent.RunFailedEvent failed -> throw failed.error();
                    default -> {
                    }
                }
            }
        }
        if (reply == null) {
            throw new IllegalStateException("the desk's run ended without a reply");
        }
        return new Answered(reply, run);
    }
}
