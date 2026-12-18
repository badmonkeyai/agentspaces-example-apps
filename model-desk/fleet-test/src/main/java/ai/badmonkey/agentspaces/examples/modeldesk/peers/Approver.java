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

import ai.badmonkey.agentspaces.agent.AgentSpaces;
import ai.badmonkey.agentspaces.api.ad.AssetCard;
import ai.badmonkey.agentspaces.api.space.Lease;
import ai.badmonkey.agentspaces.api.space.Matchers;
import ai.badmonkey.agentspaces.api.space.Space;
import ai.badmonkey.agentspaces.api.space.TakenEntry;
import ai.badmonkey.agentspaces.api.space.Template;
import ai.badmonkey.agentspaces.connect.AssetInvocations;
import ai.badmonkey.agentspaces.connect.AssetInvocations.AssetInvocation;
import ai.badmonkey.agentspaces.connect.AssetInvocations.AssetInvocationResult;
import ai.badmonkey.agentspaces.connect.hitl.Hitl;
import ai.badmonkey.agentspaces.connect.hitl.HitlTickets;
import ai.badmonkey.agentspaces.examples.modeldesk.wire.Desk;
import ai.badmonkey.agentspaces.identity.AdvertisementSigner;
import ai.badmonkey.agentspaces.identity.PeerIdentity;
import ai.badmonkey.agentspaces.runtime.FleetRuntime;

import java.time.Duration;
import java.time.Instant;
import java.time.InstantSource;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.function.Function;

/**
 * The refund desk (PLAN.md, moment 3): a desk of people as an AssetCard of shape {@code hitl:approval}, asset
 * {@value Desk#REFUND_DESK}, taking asks in the {@value Desk#DESK} space, whose issuer is this peer. It decides each ask
 * after a wait, writing its single-use ticket and then its decision ({@code ticket=true}) as the ask's result, as a
 * desk's issuer does (srad/springai-callback-updates.md SCU-A-02). In the demo, "a person" is the decide function.
 */
public final class Approver implements Decides {

    /** What a person decides: approve, and why. */
    public record Choice(boolean approve, String reason) {
    }

    private final FleetRuntime peer;
    private final AssetCard card;
    private final Space desk;
    private final Function<AssetInvocation, Choice> decide;
    private volatile Duration wait;
    private final List<AssetInvocation> asked = new CopyOnWriteArrayList<>();
    private volatile boolean running = true;
    private final Thread loop;

    public Approver(FleetRuntime peer, Duration wait, Function<AssetInvocation, Choice> decide) {
        this.peer = peer;
        this.wait = wait;
        this.decide = decide;
        AgentSpaces.GroupContext group = peer.context().group();
        this.desk = group.space(Desk.DESK);
        this.card = card(peer.identity(), group);
        publish();
        this.loop = Thread.ofVirtual().name("approver").start(this::run);
    }

    /** The desk's card id: the rule names the desk by it (not by {@code #refund}, review finding 15). */
    public String deskId() {
        return card.id();
    }

    /** The asks seen, in order. */
    @Override
    public String approver() {
        return deskId();
    }

    @Override
    public int askedCount() {
        return asked().size();
    }

    public List<AssetInvocation> asked() {
        return List.copyOf(asked);
    }

    /** How long the "person" takes from now on. */
    public void waitBeforeDeciding(Duration wait) {
        this.wait = wait;
    }

    private static AssetCard card(PeerIdentity identity, AgentSpaces.GroupContext group) {
        Map<String, String> access = new LinkedHashMap<>(Map.of("mode", "invoke", "invoke", AssetInvocations.CAPABILITY,
                "invoke-ops", "ask,status,cancel,pending,decide", "deciders", "role:refund-lead", "quorum", "1",
                "decide-within", "P3D", Hitl.SPACE, Desk.DESK));
        return new AssetCard("aspace://" + group.id().value() + "/asset/" + identity.peerId().value() + "/" + Desk.REFUND_DESK,
                identity.peerId(), group.id(), Instant.now(), Duration.ofMinutes(15), Desk.REFUND_DESK, "desk://refund",
                "Refund leads approve refunds over " + Desk.APPROVAL_LIMIT + " EUR", Hitl.SHAPE_PREFIX + "approval", "PT5M",
                Map.of(), access);
    }

    private void publish() {
        AgentSpaces.GroupContext group = peer.context().group();
        AssetCard fresh = new AssetCard(card.id(), card.issuer(), card.group(), Instant.now(), card.ttl(), card.asset(),
                card.uri(), card.description(), card.shape(), card.freshness(), card.costHints(), card.access());
        group.discovery().publish(new AdvertisementSigner().sign(fresh, peer.identity()));
    }

    private void run() {
        long republish = System.nanoTime();
        while (running) {
            try {
                if (System.nanoTime() - republish > Duration.ofMinutes(5).toNanos()) {
                    publish();
                    republish = System.nanoTime();
                }
                java.util.Optional<TakenEntry<AssetInvocation>> taken = desk.take(Template.of(AssetInvocation.class)
                        .where("asset", Matchers.eq(Desk.REFUND_DESK)), Lease.of(Duration.ofMinutes(5)), Duration.ofSeconds(1));
                if (taken.isEmpty()) {
                    continue;
                }
                AssetInvocation ask = taken.get().entry();
                asked.add(ask);
                System.out.println("  [approver] asked: " + ask.params().get(Hitl.QUESTION));
                Thread.sleep(wait.toMillis());
                Choice choice = decide.apply(ask);
                Instant now = Instant.now();
                Map<String, String> result = new LinkedHashMap<>(Map.of(Hitl.VERDICT, choice.approve() ? Hitl.APPROVED : Hitl.REJECTED,
                        Hitl.BY, "person:refund-lead", Hitl.REASON, choice.reason(), Hitl.ARGS_HASH, ask.params().get(Hitl.ARGS_HASH),
                        Hitl.DECIDED_AT, now.toString(), Hitl.VALID_UNTIL, now.plus(Duration.ofHours(1)).toString()));
                if (choice.approve()) {
                    result.put(Hitl.TICKET, "true");
                }
                AssetInvocationResult decision = new AssetInvocationResult(1, ask.invocationId(), Desk.REFUND_DESK, "ask", true,
                        result, null);
                if (choice.approve()) {
                    HitlTickets.issue(desk, Hitl.Decision.of(decision), InstantSource.system()); // the ticket first
                }
                desk.complete(taken.get(), decision, Lease.of(Duration.ofHours(1)));
                System.out.println("  [approver] " + (choice.approve() ? "approved" : "rejected") + ": " + choice.reason());
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                return;
            } catch (RuntimeException e) {
                if (!running) {
                    return;
                }
                System.err.println("  [approver] " + e);
            }
        }
    }

    @Override
    public void close() {
        running = false;
        loop.interrupt();
    }
}
