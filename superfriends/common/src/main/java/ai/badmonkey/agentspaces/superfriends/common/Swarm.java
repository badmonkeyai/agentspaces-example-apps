package ai.badmonkey.agentspaces.superfriends.common;

import ai.badmonkey.agentspaces.agent.AgentSpaces;
import ai.badmonkey.agentspaces.agent.content.Manifest;
import ai.badmonkey.agentspaces.content.Content;
import ai.badmonkey.agentspaces.content.Fetch;
import ai.badmonkey.agentspaces.content.PublishOptions;
import ai.badmonkey.agentspaces.superfriends.wire.Artifact;
import ai.badmonkey.agentspaces.superfriends.wire.Hall;

import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.nio.channels.Channels;
import java.nio.channels.SeekableByteChannel;
import java.time.Duration;
import java.time.Instant;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * The hall's files over the content swarm (CONTRACT.md section 12). A peer publishes a file once;
 * every member that fetches it verifies each piece and then serves it onward, so a file outlives
 * its publisher. The swarm is a capability of the group ({@code agentspaces.content.enabled}); on a
 * peer without it, {@link #of} is empty and the callers fall back to the inline records.
 */
public final class Swarm {

    private Swarm() {
    }

    /** The group's content swarm, when this peer enabled it. */
    public static Optional<Content> of(AgentSpaces.GroupContext group) {
        return group.provider(Content.TYPE).filter(Content.class::isInstance).map(Content.class::cast);
    }

    /** Publish options for a hall file: the hall's piece size, a name, a media type, and attrs. */
    public static PublishOptions options(String name, String mediaType, Map<String, String> attrs) {
        return PublishOptions.defaults().withPieceSize(Hall.SWARM_PIECE_SIZE).withName(name).withMediaType(mediaType)
                .withAttrs(attrs);
    }

    /**
     * Publishes an inquiry product and announces it with an {@link Artifact} in {@code reports}.
     * Empty when this peer has no swarm.
     */
    public static Optional<Artifact> announce(AgentSpaces.GroupContext group, String inquiryId, String ticker,
                                              String kind, String name, String mediaType, byte[] bytes,
                                              String publisher) {
        Optional<Content> content = of(group);
        if (content.isEmpty()) {
            return Optional.empty();
        }
        Map<String, String> attrs = new LinkedHashMap<>();
        attrs.put("kind", kind);
        attrs.put("ticker", ticker);
        attrs.put("inquiry", inquiryId);
        attrs.put("publisher", publisher);
        Manifest m = content.get().publish(bytes, options(name, mediaType, attrs).withLease(Leases.REPORTS));
        Artifact artifact = new Artifact(inquiryId, ticker, kind, name, m.root(), m.size(), m.pieces(), mediaType,
                publisher, Instant.now());
        group.space(Hall.REPORTS).write(artifact, Leases.REPORTS, Tags.of(inquiryId, ticker, kind));
        return Optional.of(artifact);
    }

    /** The filings the swarm knows for a ticker, one manifest per root, in name order. */
    public static List<Manifest> filings(Content content, String ticker) {
        Map<String, Manifest> byRoot = new LinkedHashMap<>();
        for (Content.Description d : content.search(null, null,
                Map.of("kind", Hall.ARTIFACT_FILING, "ticker", ticker), null, null, 50)) {
            byRoot.putIfAbsent(d.manifest().root(), d.manifest());
        }
        return byRoot.values().stream().sorted(Comparator.comparing(Manifest::name)).toList();
    }

    /** Fetches a root from every holder and reads it whole; empty when it does not complete in time. */
    public static Optional<byte[]> read(Content content, String root, Duration timeout) {
        Fetch fetch = content.fetch(root);
        try {
            if (!fetch.await(timeout)) {
                return Optional.empty();
            }
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            return Optional.empty();
        }
        try (SeekableByteChannel channel = fetch.open(); InputStream in = Channels.newInputStream(channel)) {
            return Optional.of(in.readAllBytes());
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    /** The citation of a file: {@code swarm:<root>}. */
    public static String uri(String root) {
        return Hall.SWARM_SCHEME + root;
    }
}
