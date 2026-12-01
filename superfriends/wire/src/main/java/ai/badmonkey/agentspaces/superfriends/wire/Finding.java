package ai.badmonkey.agentspaces.superfriends.wire;

import java.time.Instant;
import java.util.List;

/**
 * One piece of evidence a service wrote. {@code kind} is one of post, news, filing, fundamental,
 * option, price, entity, digest, web, execution, budget-exhausted. {@code about} names the
 * entities it is evidence for; {@code sources} says where it came from.
 */
public record Finding(String inquiryId, String service, String ticker, String kind, String text,
                      List<Ref> about, List<Source> sources, double confidence, Instant asOf) {
}
