package ai.badmonkey.agentspaces.superfriends.common;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * The chair's proposal question, {@code ticker=<T>;inquiry=<id>;findings=<n>;sentiment=<v>}
 * (CONTRACT.md section 8), as the analysts read it. Tolerant of blanks, missing values and
 * anything that is not {@code k=v}.
 */
public final class Questions {

    public static final String TICKER = "ticker";
    public static final String INQUIRY = "inquiry";

    private Questions() {
    }

    /** The {@code ticker} value, or null when the question carries none. */
    public static String ticker(String question) {
        return parse(question).get(TICKER);
    }

    /** The {@code inquiry} value, or null when the question carries none. */
    public static String inquiry(String question) {
        return parse(question).get(INQUIRY);
    }

    /** {@code k=v;k=v} to a map, keys and values trimmed; empty for null. */
    public static Map<String, String> parse(String question) {
        Map<String, String> out = new LinkedHashMap<>();
        if (question == null) {
            return out;
        }
        for (String part : question.split(";")) {
            int eq = part.indexOf('=');
            if (eq > 0) {
                out.put(part.substring(0, eq).trim(), part.substring(eq + 1).trim());
            }
        }
        return out;
    }
}
