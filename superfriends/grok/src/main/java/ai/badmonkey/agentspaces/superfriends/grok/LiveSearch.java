package ai.badmonkey.agentspaces.superfriends.grok;

import ai.badmonkey.agentspaces.superfriends.common.Keys;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ArrayNode;
import com.fasterxml.jackson.databind.node.ObjectNode;

import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

/**
 * Grok's Live Search over X (PLAN.md section 7.3): the x-search service's live path. The X search
 * is not an MCP server; it runs inside the xAI chat call with the {@code x} source enabled, which
 * the OpenAI-compatible client cannot ask for, so this is a direct call to xAI's REST endpoint.
 * The answer is the model's summary of recent posts and the post URLs it cited.
 */
public final class LiveSearch {

    /** What one search returned: the summary and the cited post URLs, in the order cited. */
    public record Result(String summary, List<String> citations) {
    }

    static final String DEFAULT_BASE_URL = Models.XAI_BASE_URL;
    static final int MAX_RESULTS = 10;

    private static final ObjectMapper JSON = new ObjectMapper();

    private final HttpClient http;
    private final String baseUrl;
    private final String apiKey;
    private final String model;

    public LiveSearch(String baseUrl, String apiKey, String model) {
        this.http = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(10)).build();
        this.baseUrl = Objects.requireNonNull(baseUrl, "baseUrl").replaceAll("/+$", "");
        this.apiKey = Objects.requireNonNull(apiKey, "apiKey");
        this.model = Objects.requireNonNull(model, "model");
    }

    /** The live search when {@code XAI_API_KEY} is set, null otherwise (level 0 keeps the fixture). */
    public static LiveSearch fromEnvironment(String model) {
        return Keys.has(Keys.XAI) ? new LiveSearch(DEFAULT_BASE_URL, Keys.get(Keys.XAI), model) : null;
    }

    /**
     * Asks xAI for recent posts on X about {@code query}, with the search bound to the X source and
     * citations returned. One HTTP call; a non-2xx status or an unreadable body is an IOException.
     */
    public Result search(String query) throws IOException, InterruptedException {
        ObjectNode body = JSON.createObjectNode();
        body.put("model", model);
        ArrayNode messages = body.putArray("messages");
        messages.addObject().put("role", "system").put("content",
                "You summarize what people on X are saying. Cite the posts you draw on.");
        messages.addObject().put("role", "user").put("content", query);
        ObjectNode search = body.putObject("search_parameters");
        search.put("mode", "on");
        search.put("return_citations", true);
        search.put("max_search_results", MAX_RESULTS);
        search.putArray("sources").addObject().put("type", "x");
        HttpRequest request = HttpRequest.newBuilder(URI.create(baseUrl + "/chat/completions"))
                .timeout(Duration.ofSeconds(60))
                .header("Authorization", "Bearer " + apiKey)
                .header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(JSON.writeValueAsString(body)))
                .build();
        HttpResponse<String> response = http.send(request, HttpResponse.BodyHandlers.ofString());
        if (response.statusCode() / 100 != 2) {
            throw new IOException("xAI answered " + response.statusCode() + ": " + response.body());
        }
        return parse(response.body());
    }

    /** The summary from the first choice and the citations list; package-private for the test. */
    static Result parse(String json) throws IOException {
        JsonNode root = JSON.readTree(json);
        JsonNode content = root.path("choices").path(0).path("message").path("content");
        if (content.isMissingNode() || content.isNull()) {
            throw new IOException("xAI answer carries no message content");
        }
        List<String> citations = new ArrayList<>();
        for (JsonNode c : root.path("citations")) {
            if (c.isTextual() && !c.asText().isBlank()) {
                citations.add(c.asText());
            }
        }
        return new Result(content.asText().trim(), List.copyOf(citations));
    }
}
