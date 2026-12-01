package ai.badmonkey.agentspaces.superfriends.common;

import com.fasterxml.jackson.databind.DeserializationFeature;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;

/** A lenient JSON reader for model answers: finds the first object in the text and parses it. */
public final class Json {

    private static final ObjectMapper MAPPER = new ObjectMapper()
            .configure(DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES, false);

    private Json() {
    }

    public static JsonNode object(String text) {
        if (text == null) {
            return MAPPER.createObjectNode();
        }
        int start = text.indexOf('{');
        int end = text.lastIndexOf('}');
        if (start < 0 || end <= start) {
            return MAPPER.createObjectNode();
        }
        try {
            return MAPPER.readTree(text.substring(start, end + 1));
        } catch (Exception e) {
            return MAPPER.createObjectNode();
        }
    }

    public static <T> T read(String text, Class<T> type) {
        try {
            return MAPPER.treeToValue(object(text), type);
        } catch (Exception e) {
            throw new IllegalArgumentException("not " + type.getSimpleName() + ": " + text, e);
        }
    }

    public static String text(JsonNode node, String field, String fallback) {
        JsonNode v = node.get(field);
        return v == null || v.isNull() ? fallback : v.asText();
    }

    public static double number(JsonNode node, String field, double fallback) {
        JsonNode v = node.get(field);
        return v == null || !v.isNumber() ? fallback : v.asDouble();
    }

    public static ObjectMapper mapper() {
        return MAPPER;
    }
}
