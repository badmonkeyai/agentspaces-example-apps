package ai.badmonkey.agentspaces.superfriends.fleet;

import ai.badmonkey.agentspaces.api.space.Lease;
import ai.badmonkey.agentspaces.peering.wire.Envelope;
import ai.badmonkey.agentspaces.superfriends.common.Await;
import ai.badmonkey.agentspaces.superfriends.wire.Hall;
import ai.badmonkey.agentspaces.superfriends.wire.SentimentScore;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.TreeMap;

/**
 * {@link TrafficAudit}'s cross-host form (PERF2 §4, "a measurement across two hosts"): the peers
 * of one host, bound to that host's address and seeded from another's, reporting this host's
 * frames and bytes per second by kind, its network interface's packet rate, and the JVM's CPU
 * share, over a window, idle and then under a write load on this host. Run one per host.
 *
 * <pre>java -cp ... HostAudit bind=10.0.0.2:7900 [seed=10.0.0.1:7900] [peers=3] [seconds=30]
 *     [expect=6] [load=0] [spaces=12] [iface=eth0]</pre>
 */
public final class HostAudit {
    private HostAudit() {
    }

    public static void main(String[] args) throws Exception {
        Map<String, String> a = new TreeMap<>();
        for (String arg : args) {
            int eq = arg.indexOf('=');
            a.put(arg.substring(0, eq), arg.substring(eq + 1));
        }
        String[] bind = a.getOrDefault("bind", "127.0.0.1:7900").split(":");
        String seed = a.get("seed");
        int peers = Integer.parseInt(a.getOrDefault("peers", "3"));
        int seconds = Integer.parseInt(a.getOrDefault("seconds", "30"));
        int expect = Integer.parseInt(a.getOrDefault("expect", String.valueOf(peers)));
        int load = Integer.parseInt(a.getOrDefault("load", "0"));
        int spaceCount = Integer.parseInt(a.getOrDefault("spaces", String.valueOf(Hall.SPACES.size())));
        String iface = a.getOrDefault("iface", "eth0");
        List<String> spaces = Hall.SPACES.subList(0, Math.min(spaceCount, Hall.SPACES.size()));
        String host = bind[0];
        int basePort = Integer.parseInt(bind[1]);

        List<Observer> fleet = new ArrayList<>();
        List<String> seeds = seed == null ? List.of() : List.of(seed);
        Observer first = Observer.start(seeds, spaces, host, basePort);
        fleet.add(first);
        for (int i = 1; i < peers; i++) {
            fleet.add(Observer.start(List.of(first.endpoint()), spaces, host, basePort + i));
        }
        System.out.printf(Locale.ROOT, "host %s: %d peers on ports %d..%d%s%n", host, peers, basePort,
                basePort + peers - 1, seed == null ? ", seeding" : ", seeded from " + seed);
        Await.until(Duration.ofSeconds(120), () -> first.group().runtime().membership().allMembers().size() >= expect - 1);
        System.out.printf(Locale.ROOT, "host %s: view holds %d members%n", host,
                first.group().runtime().membership().allMembers().size());
        Thread.sleep(10_000);
        measure(fleet, "idle, host " + host, seconds, iface);
        if (load > 0) {
            Thread writer = new Thread(() -> {
                int i = 0;
                while (!Thread.currentThread().isInterrupted()) {
                    first.space(Hall.SIGNALS).write(new SentimentScore("INQ-H", "ACME", "load", 0.1, i++,
                            java.time.Instant.now()), Lease.of(Duration.ofMinutes(10)));
                    try {
                        Thread.sleep(Math.max(1, 1000 / load));
                    } catch (InterruptedException e) {
                        return;
                    }
                }
            }, "host-audit-load");
            writer.setDaemon(true);
            writer.start();
            measure(fleet, "load " + load + " writes/s on host " + host, seconds, iface);
            writer.interrupt();
        } else {
            // The other host's load window: what reaches this host and what it costs here.
            measure(fleet, "while the other host loads, host " + host, seconds, iface);
        }
        for (Observer o : fleet) {
            o.close();
        }
    }

    private static long framesSent(List<Observer> fleet) {
        long sum = 0;
        for (Observer o : fleet) {
            sum += o.runtime().node().traffic().framesSent();
        }
        return sum;
    }

    private static long bytesSent(List<Observer> fleet) {
        long sum = 0;
        for (Observer o : fleet) {
            sum += o.runtime().node().traffic().bytesSent();
        }
        return sum;
    }

    private static long framesReceived(List<Observer> fleet) {
        long sum = 0;
        for (Observer o : fleet) {
            sum += o.runtime().node().traffic().framesReceived();
        }
        return sum;
    }

    private static Map<Envelope.Kind, Long> sentByKind(List<Observer> fleet) {
        Map<Envelope.Kind, Long> sum = new TreeMap<>();
        for (Observer o : fleet) {
            o.runtime().node().traffic().sentByKind().forEach((k, v) -> sum.merge(k, v, Long::sum));
        }
        return sum;
    }

    private static void measure(List<Observer> fleet, String label, int seconds, String iface) throws Exception {
        long[] p0 = ifacePackets(iface);
        long c0 = cpuMillis();
        long f0 = framesSent(fleet);
        long r0 = framesReceived(fleet);
        long b0 = bytesSent(fleet);
        Map<Envelope.Kind, Long> k0 = sentByKind(fleet);
        Thread.sleep(seconds * 1000L);
        long[] p1 = ifacePackets(iface);
        long c1 = cpuMillis();
        long f1 = framesSent(fleet);
        long r1 = framesReceived(fleet);
        long b1 = bytesSent(fleet);
        Map<Envelope.Kind, Long> k1 = sentByKind(fleet);
        StringBuilder kinds = new StringBuilder();
        k1.forEach((k, v) -> {
            long d = v - k0.getOrDefault(k, 0L);
            if (d > 0) {
                kinds.append(String.format(Locale.ROOT, " %s=%.1f", k, d / (double) seconds));
            }
        });
        System.out.printf(Locale.ROOT, "%s: %.1f frames/s sent (%.1f per peer), %.1f frames/s received, %.0f bytes/s sent, by kind:%s; "
                        + "%s packets/s in %.0f out %.0f; this JVM %.0f%% of one core%n",
                label, (f1 - f0) / (double) seconds, (f1 - f0) / (double) seconds / Math.max(1, fleet.size()),
                (r1 - r0) / (double) seconds, (b1 - b0) / (double) seconds, kinds,
                iface, (p1[0] - p0[0]) / (double) seconds, (p1[1] - p0[1]) / (double) seconds,
                (c1 - c0) / (seconds * 10.0));
    }

    /** Packets in and out on a Linux interface from /proc/net/dev; zeros where that file is absent. */
    private static long[] ifacePackets(String iface) {
        try {
            for (String line : Files.readAllLines(Path.of("/proc/net/dev"))) {
                String t = line.trim();
                if (t.startsWith(iface + ":")) {
                    String[] f = t.substring(iface.length() + 1).trim().split("\\s+");
                    return new long[] {Long.parseLong(f[1]), Long.parseLong(f[9])};
                }
            }
        } catch (IOException | RuntimeException e) {
            // not Linux, or no such interface
        }
        return new long[] {0, 0};
    }

    private static long cpuMillis() {
        return ((com.sun.management.OperatingSystemMXBean) java.lang.management.ManagementFactory
                .getOperatingSystemMXBean()).getProcessCpuTime() / 1_000_000;
    }
}
