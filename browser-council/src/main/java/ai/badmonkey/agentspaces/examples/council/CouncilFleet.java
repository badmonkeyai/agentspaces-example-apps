/*
 * Copyright 2026 Bad Monkey, Inc.
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *     http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */
package ai.badmonkey.agentspaces.examples.council;

import ai.badmonkey.agentspaces.agent.AgentSpaces;
import ai.badmonkey.agentspaces.api.space.Lease;
import ai.badmonkey.agentspaces.api.space.Space;
import ai.badmonkey.agentspaces.api.space.Template;
import ai.badmonkey.agentspaces.common.id.GroupId;
import ai.badmonkey.agentspaces.common.id.PeerId;
import ai.badmonkey.agentspaces.examples.council.Council.ArchiveReceipt;
import ai.badmonkey.agentspaces.examples.council.Council.Minute;
import ai.badmonkey.agentspaces.examples.council.Council.Motion;
import ai.badmonkey.agentspaces.identity.FileKeystore;
import ai.badmonkey.agentspaces.identity.PeerIdentity;
import ai.badmonkey.agentspaces.peering.node.PeerNode;
import ai.badmonkey.agentspaces.springai.FleetTaskScheduler;
import ai.badmonkey.agentspaces.springai.model.FleetChatModel;
import ai.badmonkey.agentspaces.springai.worker.TakeLeaseAdvisor;
import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.chat.model.ChatModel;
import org.springframework.boot.SpringBootConfiguration;
import org.springframework.boot.autoconfigure.EnableAutoConfiguration;
import org.springframework.boot.builder.SpringApplicationBuilder;
import org.springframework.context.ConfigurableApplicationContext;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Import;
import org.springframework.context.annotation.Profile;
import org.springframework.core.env.Environment;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.net.ServerSocket;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.HexFormat;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.TimeUnit;
import java.util.function.Predicate;
import java.util.function.Supplier;

import static ai.badmonkey.agentspaces.api.space.Matchers.eq;

/**
 * The committee's fleet: two Spring Boot applications on one {@code agentspaces:} configuration,
 * each a separate peer with its own identity, plus the processes around them.
 *
 * <table>
 * <tr><th>peer</th><th>holds</th><th>agents</th></tr>
 * <tr><td>speaker</td><td>the seed, the RELAY role, the ws and wss listeners, the Anthropic key, the fleet model server</td>
 *     <td>{@link Speaker}, the scripted senators of {@link Senators#on}, a {@link Clerks.Clerk}</td></tr>
 * <tr><td>floor</td><td>no key</td><td>The Contrarian, the five {@link Personas} over {@code FleetChatModel}, a {@link Clerks.Clerk}, the {@link Parliamentarian}</td></tr>
 * <tr><td>clerk (Node)</td><td>a voter of the minutes' ordered log</td><td>none: {@code agentspaces-node run clerk.yaml}</td></tr>
 * <tr><td>archive (workerd)</td><td>the Hansard Durable Object and the precedents table as AssetCards</td><td>the connector cell</td></tr>
 * <tr><td>citizen (browser)</td><td>the Citizen's seat, a resident tab</td><td>the browser senator</td></tr>
 * <tr><td>gallery (browser)</td><td>nothing: a visitor</td><td>the public scoreboard</td></tr>
 * </table>
 *
 * <p>Run it with {@code mvn -q compile exec:java}; it prints the gallery URL. With no keys the
 * personas answer through {@link Personas.Fixture}; with {@code ANTHROPIC_API_KEY} set, the
 * Speaker's peer calls Claude Haiku for them.
 */
public final class CouncilFleet {

    /** The Speaker's peer: the seed. */
    public static final String SPEAKER = "speaker";
    /** The Floor peer. */
    public static final String FLOOR = "floor";
    /** The default gallery port; the owner's portal holds 7500 and 8080. */
    public static final int DEFAULT_GALLERY_PORT = 8787;

    private static final HexFormat HEX = HexFormat.of();

    private CouncilFleet() {
    }

    // ------------------------------------------------------------------ the roles' beans

    /** Claude Haiku's stand-in, unless the haiku-live profile brings the Anthropic auto-configuration. */
    @Configuration(proxyBeanMethods = false)
    @Profile("!haiku-live")
    static class FixtureConfig {
        @Bean
        ChatModel haiku() {
            return new Personas.Fixture();
        }
    }

    /** The Speaker's peer: the Speaker agent (bound by the starter as an annotated bean). */
    @Configuration(proxyBeanMethods = false)
    static class SpeakerConfig {
        @Bean
        Speaker speaker() {
            return new Speaker();
        }
    }

    /** The Floor peer: a ChatClient over the fleet's model for the personas, and the Parliamentarian. */
    @Configuration(proxyBeanMethods = false)
    static class FloorConfig {
        @Bean
        ChatClient personaChat(FleetChatModel fleetChatModel, FleetTaskScheduler scheduler) {
            return ChatClient.builder(fleetChatModel)
                    .defaultAdvisors(new TakeLeaseAdvisor(scheduler.scheduler(), Duration.ofSeconds(30)))
                    .build();
        }

        @Bean
        Parliamentarian parliamentarian(AgentSpaces spaces, Environment env) {
            return new Parliamentarian(spaces, env.getProperty("council.peer-name", FLOOR),
                    Duration.ofSeconds(Long.parseLong(env.getProperty("council.archive-wait-seconds", "20"))));
        }
    }

    /** The Speaker's application. */
    @SpringBootConfiguration
    @EnableAutoConfiguration
    @Import({FixtureConfig.class, SpeakerConfig.class})
    public static class SpeakerApp {
    }

    /** The Floor application. */
    @SpringBootConfiguration
    @EnableAutoConfiguration
    @Import(FloorConfig.class)
    public static class FloorApp {
    }

    // ------------------------------------------------------------------ ports, keys, paths

    /** Every port the session uses. */
    public record Ports(int speakerTcp, int speakerWs, int speakerWss, int floorTcp, int clerkTcp, int gallery) {

        /** The fixed ports of the interactive demo. */
        public static Ports demo(int gallery) {
            return new Ports(7711, 7712, 7721, 7713, 7714, gallery);
        }

        /** Free ports for a test. */
        public static Ports free() throws IOException {
            int[] ports = new int[6];
            for (int i = 0; i < ports.length; i++) {
                try (ServerSocket socket = new ServerSocket(0)) {
                    ports[i] = socket.getLocalPort();
                }
            }
            return new Ports(ports[0], ports[1], ports[2], ports[3], ports[4], ports[5]);
        }

        public String seedTcp() {
            return "127.0.0.1:" + speakerTcp;
        }

        public String seedWs() {
            return "ws://127.0.0.1:" + speakerWs + "/aspace";
        }

        public String seedWss() {
            return "wss://127.0.0.1:" + speakerWss + "/aspace";
        }

        public String galleryUrl() {
            return "http://127.0.0.1:" + gallery + "/";
        }
    }

    /** The keystores: the two Java peers, the Node clerk, and the Citizen's browser identity. */
    public record Keys(Path root, PeerIdentity speaker, PeerIdentity floor, PeerIdentity citizen) {

        public static Keys under(Path root) throws IOException {
            Files.createDirectories(root.resolve(SPEAKER));
            Files.createDirectories(root.resolve(FLOOR));
            Files.createDirectories(root.resolve("citizen"));
            Files.createDirectories(root.resolve("clerk"));
            return new Keys(root, FileKeystore.loadOrCreate(root.resolve(SPEAKER)),
                    FileKeystore.loadOrCreate(root.resolve(FLOOR)), FileKeystore.loadOrCreate(root.resolve("citizen")));
        }

        public Path clerkDir() {
            return root.resolve("clerk");
        }

        public Path citizenDir() {
            return root.resolve("citizen");
        }

        /** The Citizen's key pair as the resident tab's worker stores it: PKCS#8 DER and the raw public key, hex. */
        public String citizenKeyJson(String founding) throws IOException {
            return "{\"invite\":\"" + founding + "\",\"key\":\"" + HEX.formatHex(Files.readAllBytes(citizenDir().resolve("peer.key")))
                    + "\",\"pub\":\"" + HEX.formatHex(Files.readAllBytes(citizenDir().resolve("peer.pub")))
                    + "\",\"peerId\":\"" + citizen.peerId().value() + "\"}";
        }
    }

    /** Where things are: this example, the TypeScript workspace, and the node binary. */
    public static final class Paths {
        /** The example's root, found from the working directory or from the class path. */
        public static final Path EXAMPLE = findExample();
        /** The already built TypeScript workspace. */
        public static final Path TS_ROOT = EXAMPLE.getParent().getParent().resolve("agentspaces-typescript");
        public static final Path SITE = EXAMPLE.resolve("site");
        public static final Path TOOLS = EXAMPLE.resolve("tools");

        private Paths() {
        }

        private static Path findExample() {
            Path here = Path.of("").toAbsolutePath();
            for (Path dir = here; dir != null; dir = dir.getParent()) {
                if (Files.exists(dir.resolve("tools/council-driver.mjs")) && Files.exists(dir.resolve("pom.xml"))) {
                    return dir;
                }
            }
            return here;
        }

        /** Whether the TypeScript side is in place: the built client, the browser packages, Playwright, esbuild. */
        public static String missing() {
            for (String path : new String[]{"build/src/index.js", "packages/browser/build/src/index.js",
                    "packages/webrtc/build/src/index.js", "packages/workers/build/src/index.js",
                    "packages/connect/build/src/index.js", "packages/node/build/src/cli.js",
                    "node_modules/esbuild/package.json", "node_modules/playwright/package.json"}) {
                if (!Files.exists(TS_ROOT.resolve(path))) {
                    return TS_ROOT.resolve(path).toString();
                }
            }
            return null;
        }

        public static boolean workerdPresent() {
            return Files.exists(TS_ROOT.resolve("node_modules/.bin/workerd"));
        }
    }

    // ------------------------------------------------------------------ the two Java peers

    /**
     * The properties of one peer.
     *
     * @param name    speaker or floor
     * @param ports   the session's ports
     * @param keys    the session's keys
     * @param nodeClerk the Node clerk's PeerId
     * @param origins the browser origins the listeners admit
     */
    public static Map<String, Object> properties(String name, Ports ports, Keys keys, PeerId nodeClerk, List<String> origins) {
        Map<String, Object> p = new HashMap<>();
        p.put("council.peer-name", name);
        p.put("agentspaces.keystore", keys.root().resolve(name).toString());
        // Every senator on the two Java peers and the Citizen's browser may vote; naming the Speaker
        // by agent puts VOTE at AGENT granularity, so each senator is its own counted voter.
        List<String> voters = List.of(keys.speaker().peerId().value(), keys.floor().peerId().value(),
                keys.citizen().peerId().value(), keys.speaker().peerId().value() + "/speaker");
        for (int i = 0; i < voters.size(); i++) {
            p.put("agentspaces.security.grants.vote[" + i + "]", voters.get(i));
        }
        p.put("agentspaces.security.grants.model-serve[0]", keys.speaker().peerId().value());
        if (name.equals(SPEAKER)) {
            p.put("agentspaces.bind", ports.seedTcp());
            p.put("agentspaces.transport.ws.enabled", "true");
            p.put("agentspaces.transport.ws.bind", "127.0.0.1:" + ports.speakerWs());
            p.put("agentspaces.transport.wss.enabled", "true");
            p.put("agentspaces.transport.wss.bind", "127.0.0.1:" + ports.speakerWss());
            for (int i = 0; i < origins.size(); i++) {
                p.put("agentspaces.transport.ws.allowed-origins[" + i + "]", origins.get(i));
                p.put("agentspaces.transport.wss.allowed-origins[" + i + "]", origins.get(i));
            }
        } else {
            p.put("agentspaces.bind", "127.0.0.1:" + ports.floorTcp());
            // A list bound from a higher-priority source replaces the YAML's list wholesale, so the
            // seeds travel as one scalar the YAML's seeds entry expands. The Floor dials the Node
            // clerk as well as the Speaker: a direct link for its claims to the leader and for the
            // leader's rumors back, so the log's order and the claims' stamps agree (see README).
            p.put("council.seeds", ports.seedTcp() + ",127.0.0.1:" + ports.clerkTcp());
        }
        return p;
    }

    /** Starts one peer. */
    public static ConfigurableApplicationContext start(String name, Map<String, Object> properties, boolean haikuLive) {
        List<String> profiles = new ArrayList<>();
        profiles.add(name);
        if (name.equals(SPEAKER) && haikuLive) {
            profiles.add("haiku-live");
        }
        return new SpringApplicationBuilder(name.equals(SPEAKER) ? SpeakerApp.class : FloorApp.class)
                .properties(properties)
                .profiles(profiles.toArray(String[]::new))
                .run();
    }

    /** The two Java peers, their senators, and the clerks' desk. */
    public static final class Fleet implements AutoCloseable {
        private final Map<String, ConfigurableApplicationContext> peers = new LinkedHashMap<>();
        private final Map<String, Clerks.Seat> seats = new LinkedHashMap<>();
        private final List<Object> senators = new ArrayList<>();
        private final Ports ports;
        private final Keys keys;

        private Fleet(Ports ports, Keys keys) {
            this.ports = ports;
            this.keys = keys;
        }

        /**
         * Starts the Speaker's peer and the Floor peer and seats the senators.
         *
         * @param ports     the session's ports
         * @param keys      the session's keys
         * @param nodeClerk the Node clerk's PeerId, known from its keystore before it starts
         * @param haikuLive whether the Speaker's peer calls Claude Haiku
         * @param origins   the browser origins the listeners admit
         */
        public static Fleet start(Ports ports, Keys keys, PeerId nodeClerk, boolean haikuLive, List<String> origins) {
            Fleet fleet = new Fleet(ports, keys);
            try {
                fleet.peers.put(SPEAKER, CouncilFleet.start(SPEAKER, properties(SPEAKER, ports, keys, nodeClerk, origins), haikuLive));
                fleet.seatSenators(SPEAKER);
            } catch (RuntimeException e) {
                fleet.close();
                throw e;
            }
            return fleet;
        }

        /** Starts the Floor peer, once the Node clerk it dials is listening, and seats its senators. */
        public void startFloor(PeerId nodeClerk, boolean haikuLive, List<String> origins) {
            peers.put(FLOOR, CouncilFleet.start(FLOOR, properties(FLOOR, ports, keys, nodeClerk, origins), haikuLive));
            seatSenators(FLOOR);
        }

        /** Seats one peer's senators: the scripted rules that sit there, and the personas on the Floor. */
        private void seatSenators(String name) {
            long seed = name.equals(SPEAKER) ? 20261018L : 20261118L;
            AgentSpaces.GroupContext group = group(name);
            for (Senators.Rule rule : Senators.on(name)) {
                Senators.Scripted senator = new Senators.Scripted(rule, seed++);
                group.bind(senator, rule.agentName());
                senators.add(senator);
            }
            if (name.equals(FLOOR)) {
                ChatClient chat = peer(FLOOR).getBean(ChatClient.class);
                for (Personas.Persona persona : Personas.PERSONAS) {
                    Personas.Senator senator = new Personas.Senator(persona, chat);
                    group.bind(senator, persona.agentName());
                    senators.add(senator);
                }
            }
        }

        /**
         * Kills one Java peer and brings it back: the context closes (its senators, its clerk, and
         * its Raft voter die with it), a new context starts on the same keystore and properties,
         * the senators are seated again, and the clerk's desk is seated again over the same durable
         * log (JS-N-06), so the voter rejoins at its term with its entries.
         *
         * @param name      the peer to restart (the Floor; the Speaker is the seed)
         * @param nodeClerk the Node clerk's PeerId, for the desk's member list
         * @param origins   the browser origins, as at start
         * @param haikuLive whether the Speaker's peer calls Claude Haiku
         */
        public void restart(String name, PeerId nodeClerk, List<String> origins, boolean haikuLive) {
            ConfigurableApplicationContext dead = peers.remove(name);
            seats.remove(name);
            senators.removeIf(senator -> senator instanceof Personas.Senator == name.equals(FLOOR)
                    || (senator instanceof Senators.Scripted scripted && scripted.rule().peer().equals(name)));
            if (dead != null) {
                dead.close();
            }
            peers.put(name, CouncilFleet.start(name, properties(name, ports, keys, nodeClerk, origins), haikuLive));
            seatSenators(name);
            List<PeerId> members = List.of(keys.speaker().peerId(), keys.floor().peerId(), nodeClerk);
            seats.put(name, Clerks.seat(peer(name), members, keys.root().resolve(name).resolve("minutes-log"),
                    Clerks.slowSeed(name.equals(SPEAKER) ? 4200L : 4100L)));
        }

        /**
         * Seats the two Java clerks on the desk with the Node clerk: the Floor peer first, then,
         * once the Floor peer hears a leader (the Node clerk, already canvassing), the Speaker's
         * peer, so the seed never holds the gavel first and the test knows whom to kill.
         */
        public void seatClerks(PeerId nodeClerk, Duration leaderWait) throws InterruptedException {
            List<PeerId> members = List.of(keys.speaker().peerId(), keys.floor().peerId(), nodeClerk);
            seats.put(FLOOR, Clerks.seat(peer(FLOOR), members, keys.root().resolve(FLOOR).resolve("minutes-log"),
                    Clerks.slowSeed(4100L)));
            await(() -> seats.get(FLOOR).desk().raft().leader(), leaderWait);
            seats.put(SPEAKER, Clerks.seat(peer(SPEAKER), members, keys.root().resolve(SPEAKER).resolve("minutes-log"),
                    Clerks.slowSeed(4200L)));
        }

        public Ports ports() {
            return ports;
        }

        public Keys keys() {
            return keys;
        }

        public ConfigurableApplicationContext peer(String name) {
            ConfigurableApplicationContext context = peers.get(name);
            if (context == null) {
                throw new IllegalArgumentException("no such peer: " + name);
            }
            return context;
        }

        public AgentSpaces.GroupContext group(String name) {
            return peer(name).getBean(AgentSpaces.class).group(Council.GROUP);
        }

        public PeerNode node(String name) {
            return peer(name).getBean(PeerNode.class);
        }

        public GroupId groupId() {
            return group(SPEAKER).id();
        }

        public Map<String, Clerks.Seat> seats() {
            return seats;
        }

        public List<Object> senators() {
            return senators;
        }

        /** A space, as the Speaker's peer sees it. */
        public Space space(String space) {
            return group(SPEAKER).space(space);
        }

        /** Puts a motion before the committee, as the Speaker's peer. */
        public void table(Motion motion) {
            space(Council.MOTIONS).write(motion, Lease.of(Duration.ofHours(12)));
        }

        /** The current leader of the minutes' log, as the Java seats see it. */
        public Optional<PeerId> leader() {
            for (Clerks.Seat seat : seats.values()) {
                Optional<PeerId> leader = seat.desk().raft().leader();
                if (leader.isPresent()) {
                    return leader;
                }
            }
            return Optional.empty();
        }

        @Override
        public void close() {
            List<String> names = new ArrayList<>(peers.keySet());
            Collections.reverse(names);
            for (String name : names) {
                try {
                    peers.remove(name).close();
                } catch (RuntimeException e) {
                    // closing a fleet member tolerates a peer that is already gone
                }
            }
        }
    }

    // ------------------------------------------------------------------ the gallery's static site

    /**
     * The public gallery: the built pages under site/, the session's configuration, and the Citizen's key.
     * The key is for the demo and the fleet test only: the launcher seeds the resident tab's identity
     * from {@code /citizen-key.json} because the vote grant must name the Citizen before the tab exists,
     * and it serves the file to requests from this machine alone (see {@link #fromThisMachine}). A
     * deployment takes the identity from the tab and the grant from the operator.
     */
    public static final class Gallery implements AutoCloseable {
        private final HttpServer server;

        private Gallery(HttpServer server) {
            this.server = server;
        }

        public static Gallery serve(int port, Ports ports, Keys keys) throws IOException {
            HttpServer server = HttpServer.create(new InetSocketAddress("127.0.0.1", port), 0);
            String config = "{\"seed\":\"" + ports.seedWss() + "\",\"invite\":\"" + Council.FOUNDING + "\"}";
            server.createContext("/", exchange -> {
                String path = exchange.getRequestURI().getPath();
                byte[] body;
                String type;
                try {
                    if (path.equals("/config.json")) {
                        body = config.getBytes(StandardCharsets.UTF_8);
                        type = "application/json";
                    } else if (path.equals("/citizen-key.json")) {
                        if (!fromThisMachine(exchange)) {
                            exchange.sendResponseHeaders(403, -1);
                            exchange.close();
                            return;
                        }
                        body = keys.citizenKeyJson(Council.FOUNDING).getBytes(StandardCharsets.UTF_8);
                        type = "application/json";
                    } else {
                        Path file = Paths.SITE.resolve(path.equals("/") ? "index.html" : path.substring(1)).normalize();
                        if (!file.startsWith(Paths.SITE) || !Files.isRegularFile(file)) {
                            exchange.sendResponseHeaders(404, -1);
                            exchange.close();
                            return;
                        }
                        body = Files.readAllBytes(file);
                        String name = file.getFileName().toString();
                        type = name.endsWith(".html") ? "text/html; charset=utf-8" : name.endsWith(".js") ? "text/javascript"
                                : name.endsWith(".css") ? "text/css" : name.endsWith(".json") ? "application/json"
                                : "application/octet-stream";
                    }
                    exchange.getResponseHeaders().add("Content-Type", type);
                    exchange.getResponseHeaders().add("Cache-Control", "no-store");
                    exchange.sendResponseHeaders(200, body.length);
                    try (OutputStream out = exchange.getResponseBody()) {
                        out.write(body);
                    }
                } catch (IOException e) {
                    exchange.close();
                }
            });
            server.start();
            return new Gallery(server);
        }

        /**
         * Whether a request for the Citizen's key came from this machine: the socket's peer is a loopback
         * address and the {@code Host} header names a loopback host, so a page on another site that points
         * a name of its own at 127.0.0.1 cannot read the key either.
         */
        static boolean fromThisMachine(HttpExchange exchange) {
            if (!exchange.getRemoteAddress().getAddress().isLoopbackAddress()) {
                return false;
            }
            String host = exchange.getRequestHeaders().getFirst("Host");
            if (host == null) {
                return false;
            }
            int colon = host.lastIndexOf(':');
            String name = colon > host.lastIndexOf(']') ? host.substring(0, colon) : host;
            return List.of("127.0.0.1", "localhost", "[::1]").contains(name);
        }

        @Override
        public void close() {
            server.stop(0);
        }
    }

    // ------------------------------------------------------------------ the processes around the fleet

    /** A process whose stdout lines are kept and echoed, with a waiter for a line matching a predicate. */
    public static final class Worker implements AutoCloseable {
        public final Process process;
        public final List<String> lines = new CopyOnWriteArrayList<>();
        public final String name;

        public Worker(String name, Process process) {
            this.name = name;
            this.process = process;
            Thread.ofVirtual().start(() -> {
                try (BufferedReader reader = new BufferedReader(new InputStreamReader(process.getInputStream()))) {
                    String line;
                    while ((line = reader.readLine()) != null) {
                        lines.add(line);
                        System.out.println("  [" + name + "] " + line);
                    }
                } catch (IOException ignored) {
                    // the worker ended
                }
            });
        }

        public String await(Predicate<String> wanted, Duration timeout) throws InterruptedException {
            long deadline = System.nanoTime() + timeout.toNanos();
            while (System.nanoTime() < deadline) {
                for (String line : lines) {
                    if (wanted.test(line)) {
                        return line;
                    }
                }
                if (!process.isAlive()) {
                    break;
                }
                Thread.sleep(100);
            }
            throw new AssertionError(name + " never printed what was awaited; output:\n" + String.join("\n", lines));
        }

        public long count(Predicate<String> wanted) {
            return lines.stream().filter(wanted).count();
        }

        public void send(String command) throws IOException {
            process.getOutputStream().write((command + "\n").getBytes(StandardCharsets.UTF_8));
            process.getOutputStream().flush();
        }

        @Override
        public void close() {
            process.destroy();
            try {
                process.waitFor(5, TimeUnit.SECONDS);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            }
            process.destroyForcibly();
        }
    }

    private static ProcessBuilder node(List<String> args) {
        List<String> command = new ArrayList<>();
        command.add("node");
        command.addAll(args);
        return new ProcessBuilder(command).directory(Paths.EXAMPLE.toFile()).redirectErrorStream(true);
    }

    /** Bundles the pages and the Archive Worker with esbuild (tools/build.mjs); a few hundred milliseconds. */
    public static void buildSite() throws IOException, InterruptedException {
        Process build = node(List.of(Paths.TOOLS.resolve("build.mjs").toString())).start();
        String output = new String(build.getInputStream().readAllBytes(), StandardCharsets.UTF_8);
        if (!build.waitFor(120, TimeUnit.SECONDS) || build.exitValue() != 0) {
            throw new IllegalStateException("tools/build.mjs failed:\n" + output);
        }
    }

    /** The Node clerk's PeerId from its keystore, minting it when absent ({@code agentspaces-node id}). */
    public static PeerId clerkId(Keys keys) throws IOException, InterruptedException {
        Process id = node(List.of(Paths.TS_ROOT.resolve("packages/node/build/src/cli.js").toString(), "id",
                keys.clerkDir().toString())).start();
        String output = new String(id.getInputStream().readAllBytes(), StandardCharsets.UTF_8).trim();
        if (!id.waitFor(60, TimeUnit.SECONDS) || id.exitValue() != 0) {
            throw new IllegalStateException("agentspaces-node id failed:\n" + output);
        }
        return PeerId.of(output.lines().reduce((a, b) -> b).orElseThrow());
    }

    /** Writes clerk.yaml for this session and starts the Node clerk ({@code agentspaces-node run clerk.yaml}). */
    public static Worker startClerk(Ports ports, Keys keys) throws IOException {
        Path yaml = keys.clerkDir().resolve("clerk.yaml");
        Files.writeString(yaml, """
                # The Node clerk: the third voter of the minutes' ordered log, generated per session.
                agentspaces:
                  keystore: %s
                  bind: 127.0.0.1:%d
                  tick-millis: 250
                  groups:
                    - name: %s
                      founding: %s
                      seeds: %s
                      spaces: [ motions, floor, votes, decisions, minutes, data, model-requests ]
                      ordered-logs:
                        - { space: decisions, members: [ %s, %s ], log-dir: %s }
                """.formatted(keys.clerkDir().toString(), ports.clerkTcp(), Council.GROUP, Council.FOUNDING, ports.seedTcp(),
                keys.speaker().peerId().value(), keys.floor().peerId().value(),
                keys.clerkDir().resolve("minutes-log").toString()));
        return new Worker("node clerk", node(List.of(Paths.TS_ROOT.resolve("packages/node/build/src/cli.js").toString(),
                "run", yaml.toString())).start());
    }

    /** Starts the Archive on workerd (tools/run-archive.mjs), dialing the Speaker's ws listener. */
    public static Worker startArchive(GroupId groupId, Ports ports, Path dataDir, int maxSeconds) throws IOException {
        return new Worker("archive", node(List.of(Paths.TOOLS.resolve("run-archive.mjs").toString(), groupId.value(),
                ports.seedWs(), dataDir.toString(), String.valueOf(maxSeconds))).start());
    }

    /**
     * Starts the browser driver (tools/council-driver.mjs): headless Chromium pages on the gallery,
     * in the roles named ({@code gallery}, {@code resident}, {@code caucus}), reporting JSON lines
     * and taking commands on stdin.
     */
    public static Worker startBrowsers(Ports ports, List<String> roles, int maxSeconds) throws IOException {
        return new Worker("browsers", node(List.of(Paths.TOOLS.resolve("council-driver.mjs").toString(),
                ports.galleryUrl(), String.join(",", roles), String.valueOf(maxSeconds))).start());
    }

    // ------------------------------------------------------------------ helpers

    /** Polls until the probe returns a value, or the timeout passes. */
    public static <T> Optional<T> await(Supplier<Optional<T>> probe, Duration timeout) throws InterruptedException {
        long deadline = System.nanoTime() + timeout.toNanos();
        while (System.nanoTime() < deadline) {
            Optional<T> value = probe.get();
            if (value.isPresent()) {
                return value;
            }
            Thread.sleep(150);
        }
        return Optional.empty();
    }

    /** The first entry of a type for a motion. */
    public static <T> Optional<T> first(Space space, Class<T> type, String motionId) {
        return space.read(Template.of(type).where("motionId", eq(motionId)));
    }

    /** Every entry of a type for a motion. */
    public static <T> List<T> all(Space space, Class<T> type, String motionId) {
        return space.readAll(Template.of(type).where("motionId", eq(motionId)), 100);
    }

    private static boolean flag(String name, boolean fallback) {
        String value = System.getenv(name);
        return value == null || value.isBlank() ? fallback : Boolean.parseBoolean(value);
    }

    /**
     * Runs the session interactively: the fleet, the gallery, the Node clerk, the Archive (when
     * workerd is installed), a headless Citizen unless {@code COUNCIL_HEADLESS_CITIZEN=false}, and
     * the slate of motions one by one; then stays up until interrupted.
     *
     * @param args unused
     */
    public static void main(String[] args) throws Exception {
        boolean haikuLive = System.getenv("ANTHROPIC_API_KEY") != null && !System.getenv("ANTHROPIC_API_KEY").isBlank();
        int galleryPort = Integer.parseInt(Optional.ofNullable(System.getenv("COUNCIL_GALLERY_PORT"))
                .orElse(String.valueOf(DEFAULT_GALLERY_PORT)));
        Ports ports = Ports.demo(galleryPort);
        Path root = Path.of(System.getProperty("java.io.tmpdir"), "agentspaces-browser-council");
        Keys keys = Keys.under(root);
        String missing = Paths.missing();
        if (missing != null) {
            System.err.println("the TypeScript side is not built: missing " + missing);
            System.exit(2);
        }
        buildSite();
        PeerId nodeClerk = clerkId(keys);
        List<String> origins = List.of("http://127.0.0.1:" + galleryPort, "http://localhost:" + galleryPort);
        System.out.println("\nThe Senate Committee on Keeping It Real: model " + (haikuLive ? "Claude Haiku (live)" : "fixture")
                + "\n  gallery   " + ports.galleryUrl()
                + "\n  resident  " + ports.galleryUrl() + "resident.html   (the Citizen's seat)"
                + "\n  caucus    " + ports.galleryUrl() + "caucus.html?role=acceptor and ?role=dialer"
                + "\n  wss seed  " + ports.seedWss() + "   invite " + Council.FOUNDING + "\n");
        try (Gallery gallery = Gallery.serve(galleryPort, ports, keys);
             Fleet fleet = Fleet.start(ports, keys, nodeClerk, haikuLive, origins);
             Worker clerk = startClerk(ports, keys);
             Worker archive = Paths.workerdPresent()
                     ? startArchive(fleet.groupId(), ports, root.resolve("archive"), 24 * 3600) : null;
             Worker citizen = flag("COUNCIL_HEADLESS_CITIZEN", true) ? startBrowsers(ports, List.of("resident"), 24 * 3600) : null) {
            await(() -> fleet.group(SPEAKER).runtime().membership().member(nodeClerk), Duration.ofSeconds(60))
                    .orElseThrow(() -> new IllegalStateException("the Node clerk did not join"));
            fleet.startFloor(nodeClerk, haikuLive, origins);
            fleet.seatClerks(nodeClerk, Duration.ofSeconds(60));
            if (archive != null) {
                archive.await(line -> line.contains("\"event\":\"up\""), Duration.ofSeconds(120));
            }
            if (citizen != null) {
                citizen.await(line -> line.contains("\"event\":\"resident\""), Duration.ofSeconds(120));
                System.out.println("  the Citizen is seated (headless); set COUNCIL_HEADLESS_CITIZEN=false to take the seat yourself\n");
            } else {
                System.out.println("  the committee is one vote short of quorum until a Citizen opens the resident page\n");
            }
            Thread.sleep(2000);
            for (Motion motion : Council.slate()) {
                fleet.table(motion);
                System.out.println("  tabled   " + motion.title());
                Optional<Minute> minute = await(() -> first(fleet.space(Council.MINUTES), Minute.class, motion.motionId()),
                        Duration.ofSeconds(haikuLive ? 180 : 90));
                minute.ifPresent(m -> System.out.println("  minuted  " + m.winner() + " (" + m.tally() + ") by " + m.clerk()));
                Optional<ArchiveReceipt> receipt = await(() -> first(fleet.space(Council.MINUTES), ArchiveReceipt.class,
                        motion.motionId()), Duration.ofSeconds(30));
                receipt.ifPresent(r -> System.out.println("  archived Hansard #" + r.hansardSeq() + ", precedent: " + r.precedent()));
            }
            System.out.println("\nthe session is in recess; the gallery stays open at " + ports.galleryUrl() + " (Ctrl-C to adjourn)");
            Thread.sleep(Long.MAX_VALUE);
        }
    }
}
