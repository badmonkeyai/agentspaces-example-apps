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
import ai.badmonkey.agentspaces.agent.annotation.AgentSpec;
import ai.badmonkey.agentspaces.agent.annotation.SpaceNotify;
import ai.badmonkey.agentspaces.agent.annotation.SpaceRef;
import ai.badmonkey.agentspaces.api.ad.AssetCard;
import ai.badmonkey.agentspaces.api.space.Space;
import ai.badmonkey.agentspaces.connect.AssetInvocations;
import ai.badmonkey.agentspaces.connect.AssetInvocations.AssetInvocation;
import ai.badmonkey.agentspaces.connect.AssetInvocations.AssetInvocationResult;
import ai.badmonkey.agentspaces.connect.DataQueryClient;
import ai.badmonkey.agentspaces.discovery.DiscoveryService;
import ai.badmonkey.agentspaces.examples.council.Council.ArchiveReceipt;
import ai.badmonkey.agentspaces.examples.council.Council.Minute;

import java.time.Duration;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.TimeUnit;

/**
 * The Parliamentarian: for every {@link Minute} a clerk writes, consults the Archive's precedents
 * (a KV asset, read through {@link DataQueryClient}) and records the decision in the Hansard (a
 * Durable Object asset, through {@link AssetInvocations}) under an invocation id derived from the
 * motion, so a retry under the same id, forced or not, records the decision once. The Archive is
 * the connector cell of {@code archive/} running on workerd; its cards arrive on the ads stream
 * as {@code workers://archive/do/Hansard} and {@code workers://archive/kv/PRECEDENTS}.
 */
@AgentSpec(name = "parliamentarian", description = "Consults precedent and records each decision in the Hansard once",
        goals = {"consult precedents", "record decisions"})
public final class Parliamentarian {

    private static final System.Logger LOG = System.getLogger(Parliamentarian.class.getName());

    /** The Hansard class card's asset name. */
    public static final String HANSARD = "do/Hansard";
    /** The precedents table's asset name. */
    public static final String PRECEDENTS = "kv/PRECEDENTS";
    /** The one Hansard instance the committee writes. */
    public static final String ROLL = "hansard";
    /** The operation the Parliamentarian invokes. */
    public static final String RECORD = "recordDecision";

    @SpaceRef(Council.DATA)
    Space data;

    private final DiscoveryService discovery;
    private final String name;
    private final Duration cardWait;

    public Parliamentarian(AgentSpaces spaces, String name, Duration cardWait) {
        this.discovery = Objects.requireNonNull(spaces, "spaces").group(Council.GROUP).discovery();
        this.name = Objects.requireNonNull(name, "name");
        this.cardWait = Objects.requireNonNull(cardWait, "cardWait");
    }

    /** The invocation id of a motion's record: the same on every attempt, which is what makes a retry a retry. */
    public static String invocationIdOf(String motionId) {
        return "hansard:" + motionId;
    }

    /** The Hansard's class card, once the Archive has published it. */
    public Optional<AssetCard> hansardCard() {
        return discovery.find(AssetCard.class, card -> card.asset().equals(HANSARD)).stream().findFirst();
    }

    @SpaceNotify(space = Council.MINUTES, resultSpace = Council.MINUTES, resultLease = "24h")
    public ArchiveReceipt archive(Minute minute) throws Exception {
        Optional<AssetCard> hansard = Optional.empty();
        long deadline = System.nanoTime() + cardWait.toNanos();
        while (hansard.isEmpty() && System.nanoTime() < deadline) {
            hansard = hansardCard();
            if (hansard.isEmpty()) {
                Thread.sleep(200);
            }
        }
        if (hansard.isEmpty()) {
            return new ArchiveReceipt(minute.motionId(), invocationIdOf(minute.motionId()), "no Archive present",
                    "", name);
        }
        String precedent = precedent(hansard.get(), Council.topicOf(minute.title()));
        LOG.log(System.Logger.Level.INFO, "{0}: recording {1} ({2}) in the Hansard under {3}; precedent: {4}",
                name, minute.motionId(), minute.winner(), invocationIdOf(minute.motionId()), precedent);
        Map<String, String> params = new LinkedHashMap<>();
        params.put("object", ROLL);
        params.put("motionId", minute.motionId());
        params.put("title", minute.title());
        params.put("winner", minute.winner());
        params.put("tally", minute.tally());
        params.put("precedent", precedent);
        AssetInvocationResult result = AssetInvocations.retry(data, hansard.get(),
                new AssetInvocation(AssetInvocations.VERSION, HANSARD, RECORD, params, invocationIdOf(minute.motionId())),
                Duration.ofSeconds(30)).get(40, TimeUnit.SECONDS);
        if (!result.ok()) {
            throw new IllegalStateException("the Archive refused " + RECORD + ": " + result.error() + " " + result.result());
        }
        LOG.log(System.Logger.Level.INFO, "{0}: {1} recorded as Hansard #{2}", name, minute.motionId(),
                result.result().getOrDefault("seq", "?"));
        return new ArchiveReceipt(minute.motionId(), result.invocationId(), precedent,
                result.result().getOrDefault("seq", ""), name);
    }

    /** The precedent for a topic, read from the Archive's KV table, or a note that none is on file. */
    private String precedent(AssetCard hansard, String topic) {
        DataQueryClient client = new DataQueryClient(data, name, Set.of(hansard.issuer()));
        Optional<DataQueryClient.Fetched> fetched = client.fetch(PRECEDENTS,
                Map.of("op", "get", "key", "precedent/" + topic), Duration.ofSeconds(20));
        if (fetched.isEmpty() || fetched.get().result().error() != null || fetched.get().result().rows().isEmpty()) {
            return "no precedent on file for " + topic;
        }
        return fetched.get().result().rows().get(0).getOrDefault("value", "");
    }
}
