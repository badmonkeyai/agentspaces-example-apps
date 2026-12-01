package ai.badmonkey.agentspaces.superfriends.grok;

import ai.badmonkey.agentspaces.superfriends.wire.Hall;

import java.util.concurrent.CountDownLatch;

/**
 * The grok peer as a process: {@code java -cp target/classes:$(cat target/classpath.txt)
 * ai.badmonkey.agentspaces.superfriends.grok.GrokApp}. Binds on {@code SUPERFRIENDS_BIND}
 * (default 127.0.0.1:7804), seeds from {@code SUPERFRIENDS_SEEDS} (default 127.0.0.1:7801, the
 * planner), and runs until the JVM is told to stop.
 */
public final class GrokApp {

    private GrokApp() {
    }

    public static void main(String[] args) throws InterruptedException {
        GrokPeer peer = GrokPeer.start();
        CountDownLatch stopped = new CountDownLatch(1);
        Runtime.getRuntime().addShutdownHook(new Thread(() -> {
            peer.close();
            stopped.countDown();
        }, "grok-shutdown"));
        System.out.println("grok: " + XSearch.NAME + ", " + SocialSentiment.NAME + ", " + Buzz.NAME + " and "
                + Hall.ANALYST_GROK + " bound on " + peer.config().bind() + ", seeds " + peer.config().seeds()
                + "; serving " + peer.servedModel() + (peer.live() ? " through xAI" : " (scripted, no XAI_API_KEY)")
                + "; Ctrl-C to stop");
        stopped.await();
    }
}
