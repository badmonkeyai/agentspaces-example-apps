/*
 * Copyright 2026 Bad Monkey, Inc.
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *     http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */
package ai.badmonkey.agentspaces.examples.council;

import ai.badmonkey.agentspaces.agent.AgentSpaces;
import ai.badmonkey.agentspaces.common.id.PeerId;
import org.springframework.boot.builder.SpringApplicationBuilder;
import org.springframework.context.ConfigurableApplicationContext;

import java.nio.file.Path;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;

/**
 * One Java peer as its own process, for the Compose recipe (docker/run-peer.sh): the same Spring
 * applications {@link CouncilFleet} starts in-process, with the listener, keystore, seed, and
 * grant properties given as system properties, the senators seated, and the clerk's desk formed
 * from {@code COUNCIL_MEMBERS} (the three voters' PeerIds, comma-separated).
 *
 * <pre>
 *   java -Dcouncil.peer-name=speaker -Dagentspaces.keystore=/keys/speaker ... CouncilPeer speaker
 * </pre>
 */
public final class CouncilPeer {

    private CouncilPeer() {
    }

    public static void main(String[] args) throws Exception {
        String role = args.length > 0 ? args[0] : CouncilFleet.SPEAKER;
        boolean haikuLive = role.equals(CouncilFleet.SPEAKER) && System.getenv("ANTHROPIC_API_KEY") != null
                && !System.getenv("ANTHROPIC_API_KEY").isBlank();
        List<String> profiles = new ArrayList<>(List.of(role));
        if (haikuLive) {
            profiles.add("haiku-live");
        }
        ConfigurableApplicationContext context = new SpringApplicationBuilder(
                role.equals(CouncilFleet.SPEAKER) ? CouncilFleet.SpeakerApp.class : CouncilFleet.FloorApp.class)
                .profiles(profiles.toArray(String[]::new))
                .run();
        AgentSpaces.GroupContext group = context.getBean(AgentSpaces.class).group(Council.GROUP);
        long seed = 20261018L;
        for (Senators.Rule rule : Senators.on(role)) {
            group.bind(new Senators.Scripted(rule, seed++), rule.agentName());
        }
        if (role.equals(CouncilFleet.FLOOR)) {
            var chat = context.getBean(org.springframework.ai.chat.client.ChatClient.class);
            for (Personas.Persona persona : Personas.PERSONAS) {
                group.bind(new Personas.Senator(persona, chat), persona.agentName());
            }
        }
        String members = System.getenv("COUNCIL_MEMBERS");
        if (members != null && !members.isBlank()) {
            List<PeerId> ids = new ArrayList<>();
            for (String id : members.split(",")) {
                ids.add(PeerId.of(id.trim()));
            }
            Path logDir = Path.of(System.getProperty("agentspaces.keystore", "keys")).resolve("minutes-log");
            Clerks.seat(context, ids, logDir, Clerks.slowSeed(role.equals(CouncilFleet.SPEAKER) ? 4200L : 4100L));
        }
        System.out.println(role + " up as " + group.identity().peerId().value());
        Thread.sleep(Duration.ofDays(365));
    }
}
