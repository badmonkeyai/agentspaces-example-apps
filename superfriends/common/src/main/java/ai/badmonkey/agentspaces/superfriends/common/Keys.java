package ai.badmonkey.agentspaces.superfriends.common;

/** Which vendor keys are present. Absent means the peer runs its scripted model. */
public final class Keys {

    public static final String XAI = "XAI_API_KEY";
    public static final String OPENAI = "OPENAI_API_KEY";
    public static final String ANTHROPIC = "ANTHROPIC_API_KEY";

    private Keys() {
    }

    public static boolean has(String name) {
        String value = System.getenv(name);
        return value != null && !value.isBlank();
    }

    public static String get(String name) {
        return System.getenv(name);
    }
}
