package ai.badmonkey.agentspaces.superfriends.search;

import ai.badmonkey.agentspaces.superfriends.wire.Finding;
import ai.badmonkey.agentspaces.superfriends.wire.WebSearchRequest;

import java.util.List;

/** Where the web results come from: the fixture at level 0, an MCP server when one is configured. */
public interface Searcher {

    /** The findings for one request, each {@code kind=web} with its URL as the source. */
    List<Finding> search(WebSearchRequest request);

    /** The fixture searcher, or the MCP one when {@code SUPERFRIENDS_SEARCH_MCP_URL} is set. */
    static Searcher fromEnvironment() {
        String url = SearchPeer.setting(SearchPeer.MCP_URL, null);
        if (url == null || url.isBlank()) {
            return new FixtureSearcher();
        }
        String tool = SearchPeer.setting(SearchPeer.MCP_TOOL, McpSearcher.DEFAULT_TOOL);
        return new McpSearcher(url, tool);
    }
}
