package ai.badmonkey.agentspaces.superfriends.wire;

import java.time.Instant;
import java.util.List;
import java.util.Map;

/** A person, company, place or thing, with the facts a service knows about it. Keyed by (kind, name). */
public record Entity(String inquiryId, String kind, String name, Map<String, String> facts,
                     List<Source> sources, Instant asOf) {
}
