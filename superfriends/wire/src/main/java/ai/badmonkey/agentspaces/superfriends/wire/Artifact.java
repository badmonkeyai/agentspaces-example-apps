package ai.badmonkey.agentspaces.superfriends.wire;

import java.time.Instant;

/**
 * A file in the hall's content swarm: which inquiry it belongs to, what kind of file it is
 * ({@link Hall#ARTIFACT_DOSSIER}, {@link Hall#ARTIFACT_DECK}, {@link Hall#ARTIFACT_CHART}), and
 * the content root that names its bytes. The record is the announcement; the bytes travel in
 * pieces from every member that holds them, never in the entry.
 */
public record Artifact(String inquiryId, String ticker, String kind, String name, String root, long size, int pieces,
                       String mediaType, String publisher, Instant asOf) {
}
