package ai.badmonkey.agentspaces.superfriends.search;

import java.util.concurrent.CountDownLatch;

/**
 * The newcomer (PLAN.md 7.4). Starts the search peer, seeds from the planner, publishes the
 * {@code web-search} card, and serves until the JVM is told to stop. Level 0 answers from the
 * fixture; set {@code SUPERFRIENDS_SEARCH_MCP_URL} to answer from an MCP web-search server.
 */
public final class SearchApp {

    private SearchApp() {
    }

    public static void main(String[] args) throws InterruptedException {
        CountDownLatch stop = new CountDownLatch(1);
        SearchPeer peer = SearchPeer.start();
        Runtime.getRuntime().addShutdownHook(new Thread(() -> {
            peer.close();
            stop.countDown();
        }, "search-shutdown"));
        System.out.println("superfriends search peer: web-search is on the fleet (Ctrl-C to leave)");
        stop.await();
    }
}
