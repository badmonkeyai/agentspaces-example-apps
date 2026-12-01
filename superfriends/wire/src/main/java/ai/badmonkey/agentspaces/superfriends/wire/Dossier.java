package ai.badmonkey.agentspaces.superfriends.wire;

import java.time.Instant;
import java.util.List;

/** The written research dossier, in Markdown, with the finding ids it drew on. */
public record Dossier(String inquiryId, String ticker, String markdown, List<String> findingIds, String author,
                      Instant asOf) {
}
