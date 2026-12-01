package ai.badmonkey.agentspaces.superfriends.grok;

import ai.badmonkey.agentspaces.superfriends.wire.Finding;
import com.sun.net.httpserver.HttpServer;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.List;
import java.util.concurrent.atomic.AtomicReference;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * The live x-search path against a fake xAI endpoint: the request carries the key, the model and
 * the X-only search parameters; the answer's summary and citations become one sourced finding.
 */
class LiveSearchTest {

    private static final String ANSWER = """
            {"id":"c1","choices":[{"index":0,"message":{"role":"assistant",
             "content":"  Traders on X are split on ACME: strong order book, weak margins.  "}}],
             "citations":["https://x.com/alice/status/1","https://x.com/bob/status/2",""]}
            """;

    @Test
    void asksXaiWithTheXSourceAndReadsSummaryAndCitations() throws Exception {
        AtomicReference<String> seenBody = new AtomicReference<>();
        AtomicReference<String> seenAuth = new AtomicReference<>();
        HttpServer server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.createContext("/v1/chat/completions", exchange -> {
            seenAuth.set(exchange.getRequestHeaders().getFirst("Authorization"));
            seenBody.set(new String(exchange.getRequestBody().readAllBytes(), StandardCharsets.UTF_8));
            byte[] out = ANSWER.getBytes(StandardCharsets.UTF_8);
            exchange.sendResponseHeaders(200, out.length);
            exchange.getResponseBody().write(out);
            exchange.close();
        });
        server.start();
        try {
            LiveSearch live = new LiveSearch("http://127.0.0.1:" + server.getAddress().getPort() + "/v1/", "k-test", "grok-4");
            LiveSearch.Result result = live.search("ACME today?");
            assertThat(seenAuth.get()).isEqualTo("Bearer k-test");
            assertThat(seenBody.get()).contains("\"model\":\"grok-4\"")
                    .contains("\"search_parameters\"").contains("\"mode\":\"on\"")
                    .contains("\"sources\":[{\"type\":\"x\"}]").contains("\"return_citations\":true")
                    .contains("ACME today?");
            assertThat(result.summary()).isEqualTo("Traders on X are split on ACME: strong order book, weak margins.");
            assertThat(result.citations()).containsExactly("https://x.com/alice/status/1", "https://x.com/bob/status/2");

            List<Finding> findings = XSearch.findingsFrom("INQ-1", "ACME", "ACME Robotics", result, Instant.now());
            assertThat(findings).hasSize(1);
            assertThat(findings.get(0).kind()).isEqualTo("post");
            assertThat(findings.get(0).service()).isEqualTo(XSearch.NAME);
            assertThat(findings.get(0).sources()).extracting(s -> s.url())
                    .containsExactly("https://x.com/alice/status/1", "https://x.com/bob/status/2");
        } finally {
            server.stop(0);
        }
    }

    @Test
    void aNonSuccessStatusOrAnEmptyAnswerIsAnIoException() throws Exception {
        HttpServer server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.createContext("/v1/chat/completions", exchange -> {
            byte[] out = "{\"error\":\"nope\"}".getBytes(StandardCharsets.UTF_8);
            exchange.sendResponseHeaders(429, out.length);
            exchange.getResponseBody().write(out);
            exchange.close();
        });
        server.start();
        try {
            LiveSearch live = new LiveSearch("http://127.0.0.1:" + server.getAddress().getPort() + "/v1", "k", "grok-4");
            assertThatThrownBy(() -> live.search("q")).isInstanceOf(IOException.class).hasMessageContaining("429");
        } finally {
            server.stop(0);
        }
        assertThatThrownBy(() -> LiveSearch.parse("{\"choices\":[]}")).isInstanceOf(IOException.class);
        assertThat(XSearch.findingsFrom("i", "T", "C", new LiveSearch.Result("", List.of()), Instant.now())).isEmpty();
        assertThat(LiveSearch.fromEnvironment("grok-4")).as("no key on this machine: level 0").isNull();
    }
}
