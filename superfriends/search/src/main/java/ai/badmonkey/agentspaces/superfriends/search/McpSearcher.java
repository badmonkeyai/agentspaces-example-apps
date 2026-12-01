package ai.badmonkey.agentspaces.superfriends.search;

import ai.badmonkey.agentspaces.superfriends.common.Fixtures;
import ai.badmonkey.agentspaces.superfriends.common.Json;
import ai.badmonkey.agentspaces.superfriends.wire.Finding;
import ai.badmonkey.agentspaces.superfriends.wire.Ref;
import ai.badmonkey.agentspaces.superfriends.wire.Source;
import ai.badmonkey.agentspaces.superfriends.wire.WebSearchRequest;
import dev.langchain4j.agent.tool.ToolExecutionRequest;
import dev.langchain4j.mcp.client.DefaultMcpClient;
import dev.langchain4j.mcp.client.McpClient;
import dev.langchain4j.mcp.client.transport.McpTransport;
import dev.langchain4j.mcp.client.transport.http.StreamableHttpMcpTransport;
import dev.langchain4j.service.tool.ToolExecutionResult;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/**
 * Live mode: one call to a web-search tool on an MCP server over streamable HTTP through LangChain4j's
 * MCP client ({@code langchain4j-mcp}), and the tool's text result as one {@code Finding(kind=web)}.
 * Built only when {@code SUPERFRIENDS_SEARCH_MCP_URL} is set, so level 0 never touches the network.
 * The client is created on the first call and kept; a failed call is logged and answered with the
 * fixture's findings so the service still returns its {@code ServiceDone}.
 */
public final class McpSearcher implements Searcher, AutoCloseable {

    /** Brave's MCP server names its search tool this way; Tavily's is {@code tavily-search}. */
    public static final String DEFAULT_TOOL = "brave_web_search";

    private static final Logger LOG = LoggerFactory.getLogger(McpSearcher.class);

    private final String url;
    private final String tool;
    private final Duration timeout;
    private McpClient client;

    public McpSearcher(String url, String tool) {
        this(url, tool, Duration.ofSeconds(45));
    }

    public McpSearcher(String url, String tool, Duration timeout) {
        this.url = Objects.requireNonNull(url, "url");
        this.tool = Objects.requireNonNull(tool, "tool");
        this.timeout = Objects.requireNonNull(timeout, "timeout");
    }

    @Override
    public List<Finding> search(WebSearchRequest request) {
        try {
            ToolExecutionResult result = client().executeTool(ToolExecutionRequest.builder()
                    .id(request.inquiryId() + ":" + request.ticker())
                    .name(tool)
                    .arguments(Json.mapper().writeValueAsString(Map.of("query", request.query())))
                    .build());
            if (result.isError()) {
                throw new IllegalStateException("tool " + tool + " answered an error: " + result.resultText());
            }
            String text = result.resultText() == null ? "" : result.resultText().strip();
            return List.of(new Finding(request.inquiryId(), WebSearch.SERVICE, request.ticker(), WebSearch.KIND,
                    text.isEmpty() ? "(no results for " + request.query() + ")" : text,
                    List.of(Ref.ticker(request.ticker()), Ref.company(Fixtures.of(request.ticker()).company())),
                    List.of(Source.url(url, tool + ": " + request.query())), 0.5, Instant.now()));
        } catch (Exception e) {
            LOG.warn("MCP web search at {} failed ({}); answering from the fixture", url, e.toString());
            return new FixtureSearcher().search(request);
        }
    }

    private synchronized McpClient client() {
        if (client == null) {
            McpTransport transport = new StreamableHttpMcpTransport.Builder()
                    .url(url)
                    .timeout(timeout)
                    .logRequests(false)
                    .logResponses(false)
                    .build();
            client = new DefaultMcpClient.Builder()
                    .key("superfriends-web-search")
                    .clientName("superfriends-search")
                    .transport(transport)
                    .toolExecutionTimeout(timeout)
                    .build();
        }
        return client;
    }

    @Override
    public synchronized void close() {
        if (client != null) {
            try {
                client.close();
            } catch (Exception e) {
                LOG.debug("closing the MCP client failed", e);
            }
            client = null;
        }
    }
}
