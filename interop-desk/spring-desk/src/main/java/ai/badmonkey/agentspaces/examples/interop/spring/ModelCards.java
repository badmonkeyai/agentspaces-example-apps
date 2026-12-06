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
package ai.badmonkey.agentspaces.examples.interop.spring;

import ai.badmonkey.agentspaces.agent.AgentSpaces;
import ai.badmonkey.agentspaces.api.ad.ModelCard;
import ai.badmonkey.agentspaces.identity.AdvertisementSigner;
import ai.badmonkey.agentspaces.springai.FleetContext;

import java.time.Duration;
import java.time.Instant;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * The desk's model card (SPEC §6.1a.1). The peer that serves the model publishes a signed {@link ModelCard} for it;
 * every caller finds the card in the group's discovery and asks for the model by the card's name. Only the server's
 * configuration names {@code desk-model}: the desk, Embabel and LangChain4j learn it from the card, wherever the
 * server runs.
 */
public final class ModelCards {

    /** How long a card lives; the server publishes it again at a third of that. */
    static final Duration TTL = Duration.ofMinutes(15);

    private ModelCards() {
    }

    /** Publishes this peer's card for a chat model it serves, and again before the card's lease runs out. */
    public static final class Publisher implements AutoCloseable {
        private final ModelCard card;
        private final Thread refresher;

        Publisher(FleetContext fleet, String model) {
            this.card = publish(fleet, model);
            this.refresher = Thread.ofVirtual().name("desk-model-card").start(() -> {
                while (!Thread.currentThread().isInterrupted()) {
                    try {
                        Thread.sleep(TTL.dividedBy(3));
                    } catch (InterruptedException e) {
                        return;
                    }
                    publish(fleet, model);
                }
            });
        }

        /** The card as first published. */
        public ModelCard card() {
            return card;
        }

        @Override
        public void close() {
            refresher.interrupt();
        }
    }

    /** Signs and publishes a card naming this peer as the server of a chat model. */
    static ModelCard publish(FleetContext fleet, String model) {
        AgentSpaces.GroupContext group = fleet.group();
        ModelCard card = new ModelCard(
                "aspace://" + group.id().value() + "/model/" + model + "@1/" + fleet.peerId().value(),
                fleet.peerId(), group.id(), Instant.now(), TTL, model, "1", List.of("chat"), "text", Map.of(),
                "Apache-2.0", Map.of("upstream", "scripted: DeskModel, a Spring AI ChatModel"), Map.of(), Map.of(),
                Map.of(), "provider", List.of(fleet.peerId()));
        group.discovery().publish(new AdvertisementSigner().sign(card, fleet.identity()));
        return card;
    }

    /**
     * The chat model the group's cards offer: the first card, by name, that serves {@code chat} and names a server.
     * Waits for one to arrive, since a card published on another peer reaches this one by gossip.
     *
     * @param group  the group to look in
     * @param within how long to wait
     * @return the card
     */
    public static ModelCard chat(AgentSpaces.GroupContext group, Duration within) {
        long deadline = System.nanoTime() + within.toNanos();
        while (true) {
            Optional<ModelCard> card = group.discovery()
                    .find(ModelCard.class, c -> c.serves("chat") && !c.servers().isEmpty()).stream()
                    .min(Comparator.comparing(ModelCard::name));
            if (card.isPresent()) {
                return card.get();
            }
            if (System.nanoTime() > deadline) {
                throw new IllegalStateException("no model card serves chat in group '" + group.name() + "' within "
                        + within);
            }
            try {
                Thread.sleep(100);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                throw new IllegalStateException("interrupted looking for a model card", e);
            }
        }
    }
}
