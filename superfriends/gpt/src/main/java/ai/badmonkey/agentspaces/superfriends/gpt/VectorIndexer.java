package ai.badmonkey.agentspaces.superfriends.gpt;

import ai.badmonkey.agentspaces.agent.annotation.SpaceNotify;
import ai.badmonkey.agentspaces.agent.annotation.SpaceRef;
import ai.badmonkey.agentspaces.api.space.Matchers;
import ai.badmonkey.agentspaces.api.space.Space;
import ai.badmonkey.agentspaces.api.space.Template;
import ai.badmonkey.agentspaces.spring.SpaceAgent;
import ai.badmonkey.agentspaces.superfriends.wire.Entity;
import ai.badmonkey.agentspaces.superfriends.wire.Finding;
import ai.badmonkey.agentspaces.superfriends.wire.Hall;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.ai.document.Document;
import org.springframework.ai.vectorstore.VectorStore;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * The knowledge base's semantic index (CONTRACT.md section 6): every {@link Finding} and
 * {@link Entity} written to {@code knowledge}, by any peer, becomes a {@link Document} in the
 * vector store that the vector-store feature serves as the {@code vectors} asset.
 */
@SpaceAgent(name = "vector-indexer",
        description = "Embeds every finding and entity in the hall's knowledge base into the vectors asset")
public class VectorIndexer {

    private static final Logger log = LoggerFactory.getLogger(VectorIndexer.class);

    private final VectorStore store;

    @SpaceRef(Hall.KNOWLEDGE)
    Space knowledge;

    public VectorIndexer(VectorStore store) {
        this.store = store;
    }

    @SpaceNotify(space = Hall.KNOWLEDGE, description = "Indexes a finding")
    public void onFinding(Finding finding) {
        Map<String, Object> metadata = metadata(finding.inquiryId(), finding.ticker(), finding.kind(),
                finding.service());
        metadata.put("entryId", entryId(Finding.class, finding, finding.inquiryId()));
        add(finding.text(), metadata);
    }

    @SpaceNotify(space = Hall.KNOWLEDGE, description = "Indexes an entity")
    public void onEntity(Entity entity) {
        StringBuilder text = new StringBuilder(entity.kind()).append(' ').append(entity.name());
        entity.facts().forEach((k, v) -> text.append("; ").append(k).append(": ").append(v));
        Map<String, Object> metadata = metadata(entity.inquiryId(), entity.facts().getOrDefault("ticker", ""),
                "entity", "entity-lookup");
        metadata.put("name", entity.name());
        metadata.put("entryId", entryId(Entity.class, entity, entity.inquiryId()));
        add(text.toString(), metadata);
    }

    private void add(String text, Map<String, Object> metadata) {
        if (text == null || text.isBlank()) {
            return;
        }
        try {
            store.add(List.of(Document.builder().text(text).metadata(metadata).build()));
        } catch (RuntimeException e) {
            log.warn("vector-indexer: could not index {}: {}", metadata, e.toString());
        }
    }

    private static Map<String, Object> metadata(String inquiryId, String ticker, String kind, String service) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("inquiryId", inquiryId == null ? "" : inquiryId);
        m.put("ticker", ticker == null ? "" : ticker);
        m.put("kind", kind == null ? "" : kind);
        m.put("service", service == null ? "" : service);
        return m;
    }

    /** The knowledge entry id of the record just notified, found by equality among the inquiry's entries. */
    private <T> String entryId(Class<T> type, T record, String inquiryId) {
        if (knowledge == null) {
            return "";
        }
        try {
            for (Space.Entry<T> entry : knowledge.readAllEntries(
                    Template.of(type).where("inquiryId", Matchers.eq(inquiryId)), 500)) {
                if (record.equals(entry.value())) {
                    return entry.entryId().toString();
                }
            }
        } catch (RuntimeException ignored) {
            // the view is a convenience; the document is indexed either way
        }
        return "";
    }
}
