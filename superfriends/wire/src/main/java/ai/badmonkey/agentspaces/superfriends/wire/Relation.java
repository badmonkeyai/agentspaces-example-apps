package ai.badmonkey.agentspaces.superfriends.wire;

import java.time.Instant;
import java.util.List;

/** A typed edge between two entities: {@code ACME Robotics --ceo--> Dana Vale}. */
public record Relation(String inquiryId, String service, Ref subject, String predicate, Ref object,
                       List<Source> sources, double confidence, Instant asOf) {
}
