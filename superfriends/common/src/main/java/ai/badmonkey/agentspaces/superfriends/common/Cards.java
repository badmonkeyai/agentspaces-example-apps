package ai.badmonkey.agentspaces.superfriends.common;

import ai.badmonkey.agentspaces.api.ad.AgentCard;
import ai.badmonkey.agentspaces.discovery.DiscoveryService;

import java.util.List;

/**
 * Card lookups written once. A card's {@code consumes} and {@code produces} entries are schema names:
 * the record's class name followed by {@code #} and a schema version ({@code ...XSearchRequest#v1}),
 * so a lookup by class must accept the suffix.
 */
public final class Cards {

    private Cards() {
    }

    public static boolean namesType(String schemaName, Class<?> type) {
        String name = type.getName();
        return schemaName.equals(name) || schemaName.startsWith(name + "#");
    }

    /** Whether the card's agent takes entries of this type. */
    public static boolean consumes(AgentCard card, Class<?> type) {
        return card.consumes().stream().anyMatch(s -> namesType(s, type));
    }

    public static boolean produces(AgentCard card, Class<?> type) {
        return card.produces().stream().anyMatch(s -> namesType(s, type));
    }

    /** The live cards whose agents take this type (any peer). */
    public static List<AgentCard> consumers(DiscoveryService discovery, Class<?> type) {
        return discovery.find(AgentCard.class, c -> consumes(c, type));
    }

    /** Whether any live card takes this type. */
    public static boolean anyConsumer(DiscoveryService discovery, Class<?> type) {
        return !consumers(discovery, type).isEmpty();
    }
}
