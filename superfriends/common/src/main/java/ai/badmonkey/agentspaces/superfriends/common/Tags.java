package ai.badmonkey.agentspaces.superfriends.common;

import ai.badmonkey.agentspaces.superfriends.wire.Hall;

import java.util.LinkedHashMap;
import java.util.Map;

/** The tags every hall record carries, so filters route without decoding and the console reads like a case file. */
public final class Tags {

    private Tags() {
    }

    public static Map<String, String> of(String inquiryId, String ticker, String service) {
        Map<String, String> tags = new LinkedHashMap<>();
        tags.put(Hall.TAG_INQUIRY, inquiryId);
        tags.put(Hall.TAG_TICKER, ticker);
        if (service != null && !service.isBlank()) {
            tags.put(Hall.TAG_SERVICE, service);
        }
        return tags;
    }

    /** The {@code tags = {...}} form for an annotation value: {@code "inquiry=INQ-1"}. */
    public static String inquiry(String inquiryId) {
        return Hall.TAG_INQUIRY + "=" + inquiryId;
    }
}
