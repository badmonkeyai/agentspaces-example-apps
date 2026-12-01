package ai.badmonkey.agentspaces.superfriends.fleet;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Starts the peers as child processes: each Maven peer as {@code java -cp target/classes:classpath.txt Main},
 * the graph peer through the Clojure CLI. Logs go to {@code fleet-test/target/logs/<peer>.log}.
 */
public final class Launcher implements AutoCloseable {

    public record Peer(String name, String module, String mainClass) {
    }

    public static final Peer PLANNER = new Peer("planner", "planner", "ai.badmonkey.agentspaces.superfriends.planner.PlannerApp");
    public static final Peer GPT = new Peer("gpt", "gpt", "ai.badmonkey.agentspaces.superfriends.gpt.GptApp");
    public static final Peer CLAUDE = new Peer("claude", "claude", "ai.badmonkey.agentspaces.superfriends.claude.ClaudeApp");
    public static final Peer GROK = new Peer("grok", "grok", "ai.badmonkey.agentspaces.superfriends.grok.GrokApp");
    public static final Peer SEARCH = new Peer("search", "search", "ai.badmonkey.agentspaces.superfriends.search.SearchApp");
    public static final Peer GRAPH = new Peer("graph", "graph", "superfriends.graph.core");

    private final Path root;
    private final Path logs;
    private final Map<String, Process> running = new LinkedHashMap<>();

    public Launcher(Path root) throws IOException {
        this.root = root.toAbsolutePath().normalize();
        this.logs = this.root.resolve("fleet-test/target/logs");
        Files.createDirectories(logs);
    }

    public Path root() {
        return root;
    }

    public boolean built(Peer peer) {
        if (peer == GRAPH) {
            return Files.exists(root.resolve("graph/deps.edn"));
        }
        return Files.exists(root.resolve(peer.module()).resolve("target/classpath.txt"));
    }

    /** Starts a peer bound to {@code bind}, seeding from {@code seeds}, with extra environment. */
    public Process start(Peer peer, String bind, String seeds, Map<String, String> extraEnv) throws IOException {
        List<String> command = new ArrayList<>();
        Path cwd = root.resolve(peer.module());
        if (peer == GRAPH) {
            command.addAll(List.of("clojure", "-M", "-m", peer.mainClass()));
        } else {
            String classpath = cwd.resolve("target/classes") + java.io.File.pathSeparator
                    + Files.readString(cwd.resolve("target/classpath.txt")).strip();
            String java = Path.of(System.getProperty("java.home"), "bin", "java").toString();
            command.addAll(List.of(java, "-Xmx512m", "-cp", classpath, peer.mainClass()));
        }
        ProcessBuilder builder = new ProcessBuilder(command).directory(cwd.toFile());
        builder.environment().put("SUPERFRIENDS_BIND", bind);
        builder.environment().put("SUPERFRIENDS_SEEDS", seeds);
        builder.environment().putAll(extraEnv);
        Path log = logs.resolve(peer.name() + ".log");
        builder.redirectErrorStream(true);
        builder.redirectOutput(ProcessBuilder.Redirect.appendTo(log.toFile()));
        Process process = builder.start();
        running.put(peer.name(), process);
        return process;
    }

    /**
     * Waits until something listens on {@code hostPort}. A peer that cannot reach its seed keeps retrying
     * with a backoff (5, 10, 20, then 30 s), so the seed need not be first, but the fleet forms sooner and
     * the first inquiry never waits on a retry when the seed is listening before the others start.
     */
    public static boolean awaitListening(String hostPort, java.time.Duration timeout) {
        String host = hostPort.substring(0, hostPort.lastIndexOf(':'));
        int port = Integer.parseInt(hostPort.substring(hostPort.lastIndexOf(':') + 1));
        long deadline = System.nanoTime() + timeout.toNanos();
        while (System.nanoTime() < deadline) {
            try (java.net.Socket socket = new java.net.Socket()) {
                socket.connect(new java.net.InetSocketAddress(host, port), 500);
                return true;
            } catch (IOException e) {
                try {
                    Thread.sleep(250);
                } catch (InterruptedException ie) {
                    Thread.currentThread().interrupt();
                    return false;
                }
            }
        }
        return false;
    }

    public Process process(String name) {
        return running.get(name);
    }

    /** {@code kill -9}: the fleet sees a peer die without renewing anything. */
    public void kill(String name) {
        Process process = running.remove(name);
        if (process != null) {
            process.destroyForcibly();
        }
    }

    public Path log(String name) {
        return logs.resolve(name + ".log");
    }

    @Override
    public void close() {
        for (Process process : running.values()) {
            process.destroy();
        }
        for (Process process : running.values()) {
            try {
                if (!process.waitFor(10, java.util.concurrent.TimeUnit.SECONDS)) {
                    process.destroyForcibly();
                }
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            }
        }
        running.clear();
    }
}
