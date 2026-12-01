package ai.badmonkey.agentspaces.superfriends.fleet;

import ai.badmonkey.agentspaces.agent.capability.AggregateClient;
import ai.badmonkey.agentspaces.common.crypto.Ed25519;
import ai.badmonkey.agentspaces.identity.PeerIdentity;
import ai.badmonkey.agentspaces.superfriends.common.Await;
import ai.badmonkey.agentspaces.superfriends.wire.Hall;

import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * The CPU audit's isolated experiment: N idle observer peers (no agents, no inquiries), the loopback
 * packet rate and the process CPU time with nothing happening, then again with K push-sum epochs
 * started. Also the cost of one Ed25519 sign and verify on this JDK, since the profile is all crypto.
 *
 * <pre>java -cp ... TrafficAudit [peers=3] [epochs=4] [seconds=20]</pre>
 */
public final class TrafficAudit {

    private TrafficAudit() {
    }

    public static void main(String[] args) throws Exception {
        int peers = args.length > 0 ? Integer.parseInt(args[0]) : 3;
        int epochs = args.length > 1 ? Integer.parseInt(args[1]) : 4;
        int seconds = args.length > 2 ? Integer.parseInt(args[2]) : 20;
        int spaceCount = args.length > 3 ? Integer.parseInt(args[3]) : Hall.SPACES.size();
        int entries = args.length > 4 ? Integer.parseInt(args[4]) : 0;
        int loadPerSecond = args.length > 5 ? Integer.parseInt(args[5]) : 0;   // writes per second during the window
        List<String> spaces = Hall.SPACES.subList(0, Math.min(spaceCount, Hall.SPACES.size()));

        PeerIdentity id = PeerIdentity.generate();
        byte[] msg = new byte[200];
        long t0 = System.nanoTime();
        byte[] sig = null;
        for (int i = 0; i < 500; i++) {
            sig = id.sign(msg);
        }
        long signNs = (System.nanoTime() - t0) / 500;
        t0 = System.nanoTime();
        for (int i = 0; i < 500; i++) {
            Ed25519.verify(id.publicKey(), msg, sig);
        }
        long verifyNs = (System.nanoTime() - t0) / 500;
        System.out.printf(Locale.ROOT, "ed25519 sign %.3f ms, verify %.3f ms%n", signNs / 1e6, verifyNs / 1e6);

        List<Observer> fleet = new ArrayList<>();
        Observer seed = Observer.start(List.of(), spaces);
        fleet.add(seed);
        for (int i = 1; i < peers; i++) {
            fleet.add(Observer.start(List.of(seed.endpoint()), spaces));
        }
        FLEET = fleet;
        Await.until(Duration.ofSeconds(30), () -> seed.group().runtime().membership().allMembers().size() >= peers - 1);
        for (int i = 0; i < entries; i++) {
            seed.space(Hall.KNOWLEDGE).write(new ai.badmonkey.agentspaces.superfriends.wire.Finding("INQ-A", "audit", "ACME",
                    "post", "entry " + i + " of the audit's knowledge load", List.of(), List.of(), 0.5, java.time.Instant.now()),
                    ai.badmonkey.agentspaces.api.space.Lease.of(Duration.ofDays(30)));
        }
        if (entries > 0) {
            Await.until(Duration.ofSeconds(60), () -> fleet.get(peers - 1).space(Hall.KNOWLEDGE)
                    .readAll(ai.badmonkey.agentspaces.api.space.Template.of(ai.badmonkey.agentspaces.superfriends.wire.Finding.class), entries + 1).size() >= entries);
        }
        Thread.sleep(5000);
        if (loadPerSecond > 0) {
            Thread writer = new Thread(() -> {
                int i = 0;
                while (!Thread.currentThread().isInterrupted()) {
                    seed.space(Hall.SIGNALS).write(new ai.badmonkey.agentspaces.superfriends.wire.SentimentScore("INQ-L", "ACME",
                            "load", 0.1, i++, java.time.Instant.now()), ai.badmonkey.agentspaces.api.space.Lease.of(Duration.ofMinutes(10)));
                    try {
                        Thread.sleep(Math.max(1, 1000 / loadPerSecond));
                    } catch (InterruptedException e) {
                        return;
                    }
                }
            }, "audit-load");
            writer.setDaemon(true);
            writer.start();
            measure("load, " + peers + " peers, " + loadPerSecond + " writes/s on one peer", seconds);
            writer.interrupt();
            return;
        }
        measure("idle, " + peers + " peers, " + spaces.size() + " spaces, " + entries + " entries, no epochs", seconds);

        AggregateClient aggregate = seed.group().capability(AggregateClient.class);
        for (int k = 0; k < epochs; k++) {
            aggregate.start("audit:" + k, 1.0);
        }
        Thread.sleep(3000);
        measure("idle, " + peers + " peers, " + epochs + " epochs just started on one peer", seconds);
        Thread.sleep(45_000);
        measure("idle, " + peers + " peers, " + epochs + " epochs 45 s later (settled epochs go silent)", seconds);
        for (Observer o : fleet) {
            o.close();
        }
    }

    private static List<Observer> FLEET = List.of();

    private static long framesSent() {
        long sum = 0;
        for (Observer o : FLEET) {
            sum += o.runtime().node().traffic().framesSent();
        }
        return sum;
    }

    private static java.util.Map<ai.badmonkey.agentspaces.peering.wire.Envelope.Kind, Long> sentByKind() {
        java.util.Map<ai.badmonkey.agentspaces.peering.wire.Envelope.Kind, Long> sum = new java.util.TreeMap<>();
        for (Observer o : FLEET) {
            o.runtime().node().traffic().sentByKind().forEach((k, v) -> sum.merge(k, v, Long::sum));
        }
        return sum;
    }

    private static java.util.Map<String, Long> rumorsByStream() {
        java.util.Map<String, Long> sum = new java.util.TreeMap<>();
        for (Observer o : FLEET) {
            for (var group : o.runtime().node().groups()) {
                group.gossip().rumorsSentByStream().forEach((k, v) -> sum.merge(k, v, Long::sum));
            }
        }
        return sum;
    }

    private static java.util.Map<ai.badmonkey.agentspaces.peering.wire.Envelope.Kind, Long> bytesByKind() {
        java.util.Map<ai.badmonkey.agentspaces.peering.wire.Envelope.Kind, Long> sum = new java.util.TreeMap<>();
        for (Observer o : FLEET) {
            o.runtime().node().traffic().bytesSentByKind().forEach((k, v) -> sum.merge(k, v, Long::sum));
        }
        return sum;
    }

    private static long signedFramesSent() {
        long sum = 0;
        for (Observer o : FLEET) {
            sum += o.runtime().node().signedFramesSent();
        }
        return sum;
    }

    private static long bytesSent() {
        long sum = 0;
        for (Observer o : FLEET) {
            sum += o.runtime().node().traffic().bytesSent();
        }
        return sum;
    }

    private static void measure(String label, int seconds) throws Exception {
        long p0 = loopbackPackets();
        long c0 = cpuMillis();
        long f0 = framesSent();
        long s0 = signedFramesSent();
        long b0 = bytesSent();
        var k0 = sentByKind();
        var r0 = rumorsByStream();
        var y0 = bytesByKind();
        Thread.sleep(seconds * 1000L);
        long p1 = loopbackPackets();
        long c1 = cpuMillis();
        long f1 = framesSent();
        long s1 = signedFramesSent();
        long b1 = bytesSent();
        var k1 = sentByKind();
        var r1 = rumorsByStream();
        var y1 = bytesByKind();
        StringBuilder bytesKinds = new StringBuilder();
        y1.forEach((k, v) -> {
            long d = v - y0.getOrDefault(k, 0L);
            if (d > 0) {
                bytesKinds.append(String.format(Locale.ROOT, " %s=%.0fK", k, d / (double) seconds / 1024));
            }
        });
        StringBuilder streams = new StringBuilder();
        r1.forEach((k, v) -> {
            long d = v - r0.getOrDefault(k, 0L);
            if (d > 0) {
                streams.append(String.format(Locale.ROOT, " %s=%.1f", k, d / (double) seconds));
            }
        });
        StringBuilder kinds = new StringBuilder();
        k1.forEach((k, v) -> {
            long d = v - k0.getOrDefault(k, 0L);
            if (d > 0) {
                kinds.append(String.format(Locale.ROOT, " %s=%.1f", k, d / (double) seconds));
            }
        });
        System.out.printf(Locale.ROOT, "%s: %.1f frames/s fleet-wide (%.1f per peer, %.1f of them signed), %.0f bytes/s, by kind:%s; %.0f loopback packets/s (whole host), this JVM %.0f%% of one core; rumors by stream:%s; bytes/s by kind:%s%n",
                label, (f1 - f0) / (double) seconds, (f1 - f0) / (double) seconds / Math.max(1, FLEET.size()),
                (s1 - s0) / (double) seconds,
                (b1 - b0) / (double) seconds, kinds, (p1 - p0) / (double) seconds, (c1 - c0) / (seconds * 10.0), streams, bytesKinds);
    }

    private static long loopbackPackets() throws Exception {
        Process p = new ProcessBuilder("netstat", "-ib").start();
        try (BufferedReader r = new BufferedReader(new InputStreamReader(p.getInputStream()))) {
            String line;
            while ((line = r.readLine()) != null) {
                String[] f = line.trim().split("\\s+");
                if (f.length > 9 && f[0].equals("lo0") && f[2].equals("<Link#1>")) {
                    return Long.parseLong(f[6]);
                }
            }
        }
        return 0;
    }

    private static long cpuMillis() {
        return ((com.sun.management.OperatingSystemMXBean) java.lang.management.ManagementFactory
                .getOperatingSystemMXBean()).getProcessCpuTime() / 1_000_000;
    }
}
