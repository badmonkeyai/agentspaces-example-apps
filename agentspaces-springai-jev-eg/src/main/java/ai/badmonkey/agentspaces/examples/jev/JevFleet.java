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
package ai.badmonkey.agentspaces.examples.jev;

import ai.badmonkey.agentspaces.agent.AgentSpaces;
import ai.badmonkey.agentspaces.agent.reduce.Reductions;
import ai.badmonkey.agentspaces.api.space.Lease;
import ai.badmonkey.agentspaces.api.space.Space;
import ai.badmonkey.agentspaces.api.space.Template;
import ai.badmonkey.agentspaces.examples.jev.Support.DepartmentQuality;
import ai.badmonkey.agentspaces.examples.jev.Support.Ticket;
import ai.badmonkey.agentspaces.identity.FileKeystore;
import ai.badmonkey.agentspaces.identity.PeerIdentity;
import ai.badmonkey.agentspaces.springai.FleetTaskScheduler;
import ai.badmonkey.agentspaces.springai.autoconfigure.AgentSpacesSpringAiProperties;
import ai.badmonkey.agentspaces.springai.model.FleetChatModel;
import ai.badmonkey.agentspaces.springai.worker.TakeLeaseAdvisor;
import org.springaicommunity.typesafe.TypeSafeClient;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.chat.model.ChatModel;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.boot.SpringBootConfiguration;
import org.springframework.boot.autoconfigure.EnableAutoConfiguration;
import org.springframework.boot.builder.SpringApplicationBuilder;
import org.springframework.context.ConfigurableApplicationContext;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Import;
import org.springframework.context.annotation.Profile;
import org.springframework.core.env.Environment;

import java.io.IOException;
import java.net.ServerSocket;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.Supplier;

import static ai.badmonkey.agentspaces.api.space.Matchers.eq;

/**
 * The fleet: nine Spring Boot applications on one {@code agentspaces:} configuration, each
 * a separate peer with its own identity, joined to one group over loopback TCP.
 *
 * <table>
 * <tr><th>peer</th><th>holds</th><th>agents</th></tr>
 * <tr><td>model-server</td><td>the Anthropic key</td><td>{@code ModelServer} serving Claude Haiku</td></tr>
 * <tr><td>drafter-a, drafter-b</td><td>no key</td><td>{@link Drafter} over {@code FleetChatModel}</td></tr>
 * <tr><td>judge-lead</td><td>the TypeSafe key</td><td>{@link Judge}, {@link Council.Lead}, a {@link Council.Councillor}</td></tr>
 * <tr><td>judge-b, judge-c</td><td>the TypeSafe key</td><td>a {@link Council.Councillor} each</td></tr>
 * <tr><td>billing-a, billing-b</td><td>the ordered log</td><td>{@link Billing.Clerk}</td></tr>
 * <tr><td>console</td><td>the fleet console</td><td>{@link Quality}, {@link Ledger}</td></tr>
 * </table>
 *
 * <p>Run it with {@code mvn -q compile exec:java}. With no keys it runs on {@link FixtureHaiku}
 * and {@link FixtureJev}; with {@code ANTHROPIC_API_KEY} and {@code TYPESAFE_API_KEY} set, the
 * model-server peer calls Claude Haiku and the judge peers call TypeSafe Jev.
 */
public final class JevFleet {

    /** The names of the peers, in start order; the first is the seed. */
    public static final List<String> PEERS = List.of("model-server", "drafter-a", "drafter-b", "judge-lead",
            "judge-b", "judge-c", "billing-a", "billing-b", "console");

    private JevFleet() {
    }

    // ------------------------------------------------------------------ the roles' beans

    /** Claude Haiku's stand-in, unless the haiku-live profile brings the Anthropic auto-configuration. */
    @Configuration(proxyBeanMethods = false)
    @Profile("!haiku-live")
    static class FixtureHaikuConfig {
        @Bean
        ChatModel haiku() {
            return new FixtureHaiku();
        }
    }

    /** Jev's stand-in, unless the jev-live profile lets the TypeSafe starter contribute the client. */
    @Configuration(proxyBeanMethods = false)
    @Profile("!jev-live")
    static class FixtureJevConfig {
        @Bean
        FixtureJev fixtureJev() {
            return new FixtureJev();
        }

        @Bean
        TypeSafeClient typeSafeClient(FixtureJev fixture) {
            return fixture.client();
        }
    }

    /**
     * The drafter: a ChatClient over the fleet's model, with the lease advisor. The advisor renews
     * the ticket's take by {@link Drafter#LEASE} once before each non-streamed model call, so the
     * call has that long; the model client's wait must end inside it, and the bean refuses to
     * build when it does not. A streamed call renews on an interval, set to a third of the lease.
     */
    @Configuration(proxyBeanMethods = false)
    static class DrafterConfig {
        @Bean
        Drafter drafter(FleetChatModel fleetChatModel, FleetTaskScheduler scheduler, Environment env,
                        AgentSpacesSpringAiProperties springAi, ObjectProvider<Drafter.Hook> hook) {
            Duration wait = springAi.modelClient().timeout();
            if (wait.compareTo(Drafter.LEASE) >= 0) {
                throw new IllegalStateException("agentspaces.springai.model-client.timeout (" + wait
                        + ") must be shorter than the ticket's take lease (" + Drafter.LEASE
                        + "): TakeLeaseAdvisor renews the take once before a non-streamed call");
            }
            ChatClient chat = ChatClient.builder(fleetChatModel)
                    .defaultAdvisors(new TakeLeaseAdvisor(scheduler.scheduler(), Drafter.LEASE.dividedBy(3)))
                    .build();
            return new Drafter(env.getProperty("example.peer-name", "drafter"), chat,
                    hook.getIfAvailable(() -> Drafter.Hook.NONE));
        }
    }

    /** The judge and the council lead. */
    @Configuration(proxyBeanMethods = false)
    static class JudgeConfig {
        @Bean
        Judge judge(TypeSafeClient jev, Environment env) {
            return new Judge(env.getProperty("example.peer-name", "judge"), jev);
        }

        @Bean
        Council.Lead councilLead() {
            return new Council.Lead();
        }
    }

    /** A councillor, with the concern the peer's configuration names. */
    @Configuration(proxyBeanMethods = false)
    static class CouncillorConfig {
        @Bean
        Council.Councillor councillor(TypeSafeClient jev, Environment env) {
            return new Council.Councillor(Council.Concern.valueOf(env.getProperty("example.concern", "RETENTION")), jev);
        }
    }

    /** The console peer's agents: the reduce and the ledger view. */
    @Configuration(proxyBeanMethods = false)
    static class ConsoleConfig {
        @Bean
        Quality quality() {
            return new Quality();
        }

        @Bean
        Ledger ledger(AgentSpaces spaces) {
            return new Ledger(spaces.group(Support.GROUP).space(Support.VERDICTS));
        }
    }

    // ------------------------------------------------------------------ the applications

    /** The model-server peer: holds the Anthropic key, serves Haiku to the fleet. */
    @SpringBootConfiguration
    @EnableAutoConfiguration
    @Import(FixtureHaikuConfig.class)
    public static class ModelServerApp {
    }

    /** A drafter peer: no key, a ChatClient over the fleet. */
    @SpringBootConfiguration
    @EnableAutoConfiguration
    @Import(DrafterConfig.class)
    public static class DrafterApp {
    }

    /** The judge-lead peer: the TypeSafe key, the judge, the council lead, one councillor. */
    @SpringBootConfiguration
    @EnableAutoConfiguration
    @Import({FixtureJevConfig.class, JudgeConfig.class, CouncillorConfig.class})
    public static class JudgeLeadApp {
    }

    /** A councillor peer: the TypeSafe key, one councillor. */
    @SpringBootConfiguration
    @EnableAutoConfiguration
    @Import({FixtureJevConfig.class, CouncillorConfig.class})
    public static class CouncillorApp {
    }

    /** A billing peer: its clerk binds once the desk forms. */
    @SpringBootConfiguration
    @EnableAutoConfiguration
    public static class BillingApp {
    }

    /** The console peer: the fleet console, the quality reduce, the ledger. */
    @SpringBootConfiguration
    @EnableAutoConfiguration
    @Import(ConsoleConfig.class)
    public static class ConsoleApp {
    }

    // ------------------------------------------------------------------ starting the fleet

    /**
     * The properties of one peer.
     *
     * @param name     the peer's name, one of {@link #PEERS}
     * @param port     the port to listen on
     * @param seedPort the seed's port, or 0 for the seed itself
     * @param extra    further properties, such as the model-serve grant
     * @return the properties
     */
    public static Map<String, Object> node(String name, int port, int seedPort, Map<String, Object> extra) {
        Map<String, Object> properties = new HashMap<>(Map.of(
                "example.peer-name", name,
                "agentspaces.bind", "127.0.0.1:" + port));
        if (seedPort > 0) {
            // A list bound from a higher-priority source replaces the YAML's list wholesale, so the
            // seed travels as a scalar the YAML's seeds entry expands.
            properties.put("example.seeds", "127.0.0.1:" + seedPort);
        }
        if (name.startsWith("judge-")) {
            properties.put("example.concern", switch (name) {
                case "judge-lead" -> "RETENTION";
                case "judge-b" -> "PERSON";
                default -> "RISK";
            });
        }
        properties.putAll(extra);
        return properties;
    }

    /** The application class of a peer. */
    public static Class<?> app(String name) {
        return switch (name) {
            case "model-server" -> ModelServerApp.class;
            case "drafter-a", "drafter-b" -> DrafterApp.class;
            case "judge-lead" -> JudgeLeadApp.class;
            case "judge-b", "judge-c" -> CouncillorApp.class;
            case "billing-a", "billing-b" -> BillingApp.class;
            case "console" -> ConsoleApp.class;
            default -> throw new IllegalArgumentException("unknown peer " + name);
        };
    }

    /** The role profile of a peer, plus the live profile when the peer holds a key that is set. */
    public static List<String> profiles(String name, boolean haikuLive, boolean jevLive) {
        List<String> profiles = new ArrayList<>();
        switch (name) {
            case "model-server" -> {
                profiles.add("model-server");
                if (haikuLive) {
                    profiles.add("haiku-live");
                }
            }
            case "drafter-a", "drafter-b" -> profiles.add("drafter");
            case "judge-lead", "judge-b", "judge-c" -> {
                if (jevLive) {
                    profiles.add("jev-live");
                }
            }
            case "console" -> profiles.add("console");
            default -> { }
        }
        return profiles;
    }

    /**
     * Starts one peer.
     *
     * @param name       the peer's name
     * @param properties its properties, from {@link #node}
     * @param profiles   its profiles, from {@link #profiles}
     * @param hook       the drafter hook, or null
     * @return the running context
     */
    public static ConfigurableApplicationContext start(String name, Map<String, Object> properties,
                                                       List<String> profiles, Drafter.Hook hook) {
        SpringApplicationBuilder builder = new SpringApplicationBuilder(app(name))
                .properties(properties)
                .profiles(profiles.toArray(String[]::new));
        if (hook != null) {
            builder.initializers(context -> context.getBeanFactory().registerSingleton("drafterHook", hook));
        }
        return builder.run();
    }

    /** The whole fleet, started in order, with the billing desk formed. */
    public static final class Fleet implements AutoCloseable {
        private final Map<String, ConfigurableApplicationContext> peers = new LinkedHashMap<>();
        private final List<Billing.Seat> desk = new ArrayList<>();
        private final PeerIdentity modelServer;

        private Fleet(PeerIdentity modelServer) {
            this.modelServer = modelServer;
        }

        /**
         * Starts the fleet.
         *
         * @param ports       nine free ports, one per peer in {@link #PEERS} order
         * @param keystore    a directory for the model-server's identity, which the model-serve grant names
         * @param consolePort the console's HTTP port
         * @param haikuLive   whether the model-server calls Claude Haiku
         * @param jevLive     whether the judges call TypeSafe Jev
         * @param hook        the drafter hook, or null
         * @return the running fleet
         */
        public static Fleet start(int[] ports, Path keystore, int consolePort, boolean haikuLive, boolean jevLive,
                                  Drafter.Hook hook) throws IOException {
            Files.createDirectories(keystore);
            PeerIdentity modelServer = FileKeystore.loadOrCreate(keystore);
            Fleet fleet = new Fleet(modelServer);
            try {
                for (int i = 0; i < PEERS.size(); i++) {
                    String name = PEERS.get(i);
                    Map<String, Object> extra = new HashMap<>();
                    // Only the model-server peer may answer model requests; every peer checks this.
                    extra.put("agentspaces.security.grants.model-serve[0]", modelServer.peerId().value());
                    if (name.equals("model-server")) {
                        extra.put("agentspaces.keystore", keystore.toString());
                    }
                    if (name.equals("console")) {
                        extra.put("example.console-port", consolePort);
                    }
                    fleet.peers.put(name, JevFleet.start(name, node(name, ports[i], i == 0 ? 0 : ports[0], extra),
                            profiles(name, haikuLive, jevLive), name.startsWith("drafter-") ? hook : null));
                }
                fleet.desk.addAll(Billing.formDesk(List.of(fleet.peer("billing-a"), fleet.peer("billing-b"))));
            } catch (RuntimeException e) {
                fleet.close();
                throw e;
            }
            return fleet;
        }

        /** The model-server's identity, which the model-serve grant names. */
        public PeerIdentity modelServer() {
            return modelServer;
        }

        /** A peer's context. */
        public ConfigurableApplicationContext peer(String name) {
            ConfigurableApplicationContext context = peers.get(name);
            if (context == null) {
                throw new IllegalArgumentException("no such peer: " + name);
            }
            return context;
        }

        /** The billing desk's seats. */
        public List<Billing.Seat> desk() {
            return desk;
        }

        /** A space, as the console peer sees it. */
        public Space space(String space) {
            return peer("console").getBean(AgentSpaces.class).group(Support.GROUP).space(space);
        }

        /** The ledger, as the console peer reads it. */
        public Ledger ledger() {
            return peer("console").getBean(Ledger.class);
        }

        /** Closes one peer: the fleet's view of a process that died. */
        public void kill(String name) {
            ConfigurableApplicationContext context = peers.remove(name);
            if (context != null) {
                context.close();
            }
        }

        /** Writes a customer message into the inbox, as the console peer. */
        public void submit(String ticketId, String customer, String message) {
            space(Support.INBOX).write(new Ticket(ticketId, customer, message, 1, ""), Lease.of(Duration.ofHours(12)));
        }

        @Override
        public void close() {
            List<String> names = new ArrayList<>(peers.keySet());
            java.util.Collections.reverse(names);
            for (String name : names) {
                try {
                    peers.remove(name).close();
                } catch (RuntimeException e) {
                    // closing a fleet member tolerates a peer that is already gone
                }
            }
        }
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

    /** The first entry of a type for a ticket. */
    /** The ticket's outcome of this type, or the judge's give-up record if it came first. */
    private static Optional<Object> outcome(Space space, Class<?> type, String ticketId) {
        Optional<?> done = first(space, type, ticketId);
        if (done.isPresent()) {
            return Optional.of(done.get());
        }
        return first(space, Support.GaveUp.class, ticketId).map(Object.class::cast);
    }

    public static <T> Optional<T> first(Space space, Class<T> type, String ticketId) {
        return space.read(Template.of(type).where("ticketId", eq(ticketId)));
    }

    /** Every entry of a type for a ticket. */
    public static <T> List<T> all(Space space, Class<T> type, String ticketId) {
        return space.readAll(Template.of(type).where("ticketId", eq(ticketId)), 100);
    }

    /**
     * The current quality score of a department: the accumulator with the most steps. Between a
     * successor's write and its predecessor's retirement two are visible, and {@code Reductions.current}
     * returns the newer.
     */
    public static Optional<DepartmentQuality> quality(Space verdicts, String department) {
        return Reductions.current(verdicts, DepartmentQuality.class, Quality.NAME, department)
                .map(Space.Entry::value);
    }

    /** Nine free ports. */
    public static int[] freePorts(int count) throws IOException {
        int[] ports = new int[count];
        for (int i = 0; i < count; i++) {
            try (ServerSocket socket = new ServerSocket(0)) {
                ports[i] = socket.getLocalPort();
            }
        }
        return ports;
    }

    /**
     * Runs the demo: the fleet, three customer messages, and the ledger.
     *
     * @param args unused
     */
    public static void main(String[] args) throws Exception {
        boolean haikuLive = System.getenv("ANTHROPIC_API_KEY") != null && !System.getenv("ANTHROPIC_API_KEY").isBlank();
        boolean jevLive = System.getenv("TYPESAFE_API_KEY") != null && !System.getenv("TYPESAFE_API_KEY").isBlank();
        int[] ports = new int[PEERS.size()];
        for (int i = 0; i < ports.length; i++) {
            ports[i] = 7711 + i;
        }
        Path keystore = Path.of(System.getProperty("java.io.tmpdir"), "agentspaces-jev-model-server");
        System.out.println("\njev fleet: haiku " + (haikuLive ? "live" : "fixture") + ", jev "
                + (jevLive ? "live" : "fixture") + ", console at http://localhost:7595/");
        long t0 = System.nanoTime();
        try (Fleet fleet = Fleet.start(ports, keystore, 7595, haikuLive, jevLive, null)) {
            long startedMillis = (System.nanoTime() - t0) / 1_000_000;
            Thread.sleep(3000);
            long submitted = System.nanoTime();
            fleet.submit("T-1", "Dana", "My card was charged twice for the same order and I want the duplicate refunded.");
            fleet.submit("T-2", "Luis", "The webhook integration stopped firing after your update last night; our orders are stuck.");
            fleet.submit("T-3", "Priya", "This is the third time I have written and nobody answers. Cancel everything, I am disputing the charge with my bank.");
            Space verdicts = fleet.space(Support.VERDICTS);
            // Each ticket ends one of two ways: its outcome (a reply, or for T-3 the billing receipt), or the
            // judge giving up after its last failed draft. Wait for whichever comes, so a live model whose
            // drafts keep failing doesn't hold the demo for the whole ceiling.
            // All three are polled together, so each time is when that ticket settled, not when the demo looked.
            Map<String, Class<?>> outcomes = new LinkedHashMap<>();
            outcomes.put("T-1", Support.Reply.class);
            outcomes.put("T-2", Support.Reply.class);
            outcomes.put("T-3", Support.BillingReceipt.class);
            Map<String, Long> settled = new LinkedHashMap<>();
            long deadline = submitted + Duration.ofSeconds(240).toNanos();
            while (settled.size() < outcomes.size() && System.nanoTime() < deadline) {
                for (Map.Entry<String, Class<?>> ticket : outcomes.entrySet()) {
                    if (!settled.containsKey(ticket.getKey())
                            && outcome(verdicts, ticket.getValue(), ticket.getKey()).isPresent()) {
                        settled.put(ticket.getKey(), (System.nanoTime() - submitted) / 1_000_000);
                    }
                }
                Thread.sleep(50);
            }
            await(() -> quality(verdicts, "billing").filter(q -> q.judged() >= 3), Duration.ofSeconds(60));
            await(() -> quality(verdicts, "technical"), Duration.ofSeconds(60));
            Thread.sleep(2000);
            long totalMillis = (System.nanoTime() - t0) / 1_000_000;
            System.out.println("\nledger:");
            fleet.ledger().lines().forEach(line -> System.out.println("  " + line));
            long served = fleet.peer("model-server")
                    .getBean(ai.badmonkey.agentspaces.springai.model.ModelServer.class).served();
            long jevCalls = 0;
            for (String judge : List.of("judge-lead", "judge-b", "judge-c")) {
                FixtureJev fixture = fleet.peer(judge).getBeanProvider(FixtureJev.class).getIfAvailable();
                jevCalls += fixture == null ? 0 : fixture.calls();
            }
            System.out.printf(java.util.Locale.ROOT, "%nmeasured (haiku %s, jev %s):%n"
                            + "  fleet of %d peers started in %d ms%n"
                            + "  tickets settled after submission: T-1 %d ms, T-2 %d ms, T-3 %d ms%n"
                            + "  model requests served by the model-server: %d%n"
                            + "  System One requests across the three judge peers: %s%n"
                            + "  whole run: %d ms%n%n",
                    haikuLive ? "live" : "fixture", jevLive ? "live" : "fixture", PEERS.size(), startedMillis,
                    settled.getOrDefault("T-1", -1L), settled.getOrDefault("T-2", -1L),
                    settled.getOrDefault("T-3", -1L), served,
                    jevLive ? "not counted (live Jev)" : String.valueOf(jevCalls), totalMillis);
        }
    }
}
