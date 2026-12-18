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

import ai.badmonkey.agentspaces.api.ad.GroupAdvertisement;
import ai.badmonkey.agentspaces.api.space.ConflictStrategyType;
import ai.badmonkey.agentspaces.api.warrants.Permission;
import ai.badmonkey.agentspaces.api.warrants.RoleBook;
import ai.badmonkey.agentspaces.api.warrants.WarrantRules;
import ai.badmonkey.agentspaces.common.codec.CborCodec;
import ai.badmonkey.agentspaces.examples.modeldesk.wire.Desk;
import ai.badmonkey.agentspaces.identity.PeerIdentity;
import ai.badmonkey.agentspaces.peering.node.GroupFounding;
import ai.badmonkey.agentspaces.peering.node.SignedGroupAdvertisement;
import ai.badmonkey.agentspaces.runtime.FleetRuntime;
import ai.badmonkey.agentspaces.space.warrants.GroupWarrants;

import java.time.Duration;
import java.time.Instant;
import java.util.Base64;
import java.util.List;
import java.util.Map;

/**
 * The desk's group, warranted (srad/warrants-parity.md §7.3, D2): this JVM holds the founder's key, signs the founding,
 * and hands the JVMs the founding document; the founder's peer writes the role book and grants the refund role. Who may
 * approve a refund is then a warrant: the rule names {@code role:refund-lead}, and a holder decides with no desk.
 *
 * @param founder  the founder's key
 * @param document the signed founding, base64 CBOR, as {@code founding-document} takes it
 */
public record Warranted(PeerIdentity founder, String document) {

    /** Founds the desk's group with a new key. */
    public static Warranted found() {
        PeerIdentity founder = PeerIdentity.generate();
        SignedGroupAdvertisement founding = GroupFounding.found(founder, Desk.GROUP, GroupAdvertisement.MembershipPolicy.OPEN,
                ConflictStrategyType.LEASE_RACE, GroupAdvertisement.GossipParameters.defaults(), Instant.now(),
                Duration.ofDays(1));
        return new Warranted(founder, Base64.getEncoder().encodeToString(CborCodec.defaultCodec().toBytes(founding)));
    }

    /** The system properties that switch a desk JVM's configuration to this founding (its application.yml). */
    public List<String> jvmArgs() {
        return List.of("-Dmodeldesk.founding=", "-Dmodeldesk.founding-document=" + document, "-Dmodeldesk.authz=warrants");
    }

    /**
     * On the founder's peer: names the refund role in the role book (the open posture kept) and grants it to a peer.
     *
     * @param founderPeer the runtime started with {@link #founder()}
     * @param holder      the peer that approves refunds
     */
    public void grantRefundRole(FleetRuntime founderPeer, PeerIdentity holder) {
        GroupWarrants warrants = founderPeer.spaces().group(Desk.GROUP).warrants()
                .orElseThrow(() -> new IllegalStateException("the founder's peer has no warrants: not a warranted group"));
        warrants.writeBook("open", List.of(), Map.of(Desk.REFUND_ROLE, new RoleBook.CustomRole("approves refunds over the limit",
                List.of(Permission.parse("write " + Desk.CONSTRAINTS + " own")))), Map.of());
        warrants.grant(WarrantRules.peerSubject(holder.peerId()), List.of(Desk.REFUND_ROLE), Duration.ofDays(1));
    }
}
