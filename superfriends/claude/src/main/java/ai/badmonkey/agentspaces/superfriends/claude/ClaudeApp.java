package ai.badmonkey.agentspaces.superfriends.claude;

import ai.badmonkey.agentspaces.superfriends.common.Keys;
import io.micronaut.context.ApplicationContext;
import io.micronaut.runtime.Micronaut;

import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CountDownLatch;

/**
 * The claude peer: Micronaut 5.2, the AgentSpaces Micronaut LangChain4j bridge, Anthropic.
 * The Librarian of the hall: entity-lookup, document-digest, report and deck; the
 * analyst-claude ballot; one seat on the orders desk.
 *
 * <p>Level 0 (no {@code ANTHROPIC_API_KEY}): {@code langchain4j.anthropic.enabled=false} and
 * {@code superfriends.scripted=true}, so the {@link ScriptedModel} serves {@code claude-opus-4-6}.
 * With the key: the provider model is enabled and the scripted one is not. The decision is made
 * here, in {@code main}, from the key's presence (CONTRACT.md section 3).
 *
 * <p>Environment: {@code SUPERFRIENDS_BIND} (default 127.0.0.1:7803), {@code SUPERFRIENDS_SEEDS}
 * (comma-separated, default 127.0.0.1:7801), {@code SUPERFRIENDS_HTTP_PORT} (unset: no HTTP server).
 */
public final class ClaudeApp {

    private ClaudeApp() {
    }

    public static void main(String[] args) throws InterruptedException {
        boolean live = Keys.has(Keys.ANTHROPIC);
        Map<String, Object> properties = new LinkedHashMap<>();
        properties.put("langchain4j.anthropic.enabled", Boolean.toString(live));
        properties.put("superfriends.scripted", Boolean.toString(!live));
        // A comma-separated seed list: the YAML binds a single host:port; several need a list.
        String seeds = System.getenv("SUPERFRIENDS_SEEDS");
        if (seeds != null && seeds.contains(",")) {
            List<String> list = Arrays.stream(seeds.split(",")).map(String::trim).filter(s -> !s.isEmpty()).toList();
            properties.put("agentspaces.groups[0].seeds", list);
        }
        String httpPort = System.getenv("SUPERFRIENDS_HTTP_PORT");
        if (httpPort != null && !httpPort.isBlank()) {
            // The embedded server (and with it the MCP export over HTTP) only when asked for.
            Micronaut.build(args).properties(properties).banner(false).start();
            return;
        }
        ApplicationContext context = ApplicationContext.run(properties);
        CountDownLatch stopped = new CountDownLatch(1);
        Runtime.getRuntime().addShutdownHook(new Thread(() -> {
            context.close();
            stopped.countDown();
        }, "superfriends-claude-shutdown"));
        System.out.println("superfriends-claude running" + (live ? " (Anthropic live)" : " (scripted, level 0)")
                + "; HTTP off (set SUPERFRIENDS_HTTP_PORT to serve MCP); Ctrl-C to stop");
        stopped.await();
    }
}
