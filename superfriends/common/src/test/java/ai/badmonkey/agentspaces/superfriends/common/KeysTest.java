package ai.badmonkey.agentspaces.superfriends.common;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * The build hides the vendor keys from every test JVM and from the peers a test spawns (Surefire's
 * {@code excludedEnvironmentVariables}), so every test runs the scripted models whatever keys the shell exports.
 */
class KeysTest {

    @Test
    void aTestSeesNoVendorKey() {
        assertThat(Keys.has(Keys.XAI)).as(Keys.XAI).isFalse();
        assertThat(Keys.has(Keys.OPENAI)).as(Keys.OPENAI).isFalse();
        assertThat(Keys.has(Keys.ANTHROPIC)).as(Keys.ANTHROPIC).isFalse();
    }
}
