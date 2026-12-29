/*
 * Copyright 2026 Bad Monkey, Inc.
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *      https://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */
package ai.badmonkey.agentspaces.examples.interop.test;

import ai.badmonkey.agentspaces.api.ad.ModelCard;
import ai.badmonkey.agentspaces.api.space.Template;
import ai.badmonkey.agentspaces.examples.interop.customer.Customer;
import ai.badmonkey.agentspaces.examples.interop.wire.Desk;
import ai.badmonkey.agentspaces.examples.interop.wire.Desk.Answer;
import ai.badmonkey.agentspaces.examples.interop.wire.Desk.Ask;
import ai.badmonkey.agentspaces.examples.interop.wire.Desk.TopicCloud;
import ai.badmonkey.agentspaces.langchain4j.memory.SpaceSessionStore;
import ai.badmonkey.agentspaces.runtime.FleetRuntime;
import ai.badmonkey.agentspaces.runtime.PropertiesLoader;
import ai.badmonkey.agentspaces.springai.agent.FleetCallEvent;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import dev.langchain4j.data.message.AiMessage;
import dev.langchain4j.data.message.ChatMessage;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.net.ServerSocket;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicReference;
import java.util.function.BooleanSupplier;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * The interop desk end to end (README.md): the Spring JVM (Spring AI Agent {@code GraphAgent}, Embabel, LangChain4j,
 * the model server) and the Micronaut JVM (the history, the Groovy topic cloud, the Clojure guardrail) as their own
 * processes. Covers billing/redaction, delivery, guardrail refusal and pass, caller {@code aspace.session}
 * propagation, reactive {@code TopicCloud} publication, and cross-replica checkpoint failover.
 */
class InteropDeskTest {

    private static final Path ROOT = resolveRoot();
    private static final String SIGNATURE = ai.badmonkey.agentspaces.langchain4j.model.WireMapping.PAYLOAD_PREFIX
            + "anthropic.signature";
    private static final ObjectMapper JSON = new ObjectMapper();
    private final List<Process> processes = new ArrayList<>();
    private final HttpClient httpClient = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(10)).build();

    private static Path resolveRoot() {
        String basedir = System.getProperty("basedir");
        Path cursor = (basedir != null && !basedir.isBlank() ? Path.of(basedir) : Path.of("")).toAbsolutePath();
        while (cursor != null) {
            if (Files.exists(cursor.resolve("spring-desk/pom.xml"))
                    && Files.exists(cursor.resolve("micronaut-desk/pom.xml"))) {
                return cursor;
            }
            cursor = cursor.getParent();
        }
        throw new IllegalStateException("could not locate interop-desk root from " + Path.of("").toAbsolutePath());
    }

    @AfterEach
    void stop() {
        httpClient.close();
        for (Process p : processes) {
            p.destroy();
        }
        for (Process p : processes) {
            try {
                if (!p.waitFor(10, TimeUnit.SECONDS)) {
                    p.destroyForcibly();
                }
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                p.destroyForcibly();
            }
        }
        processes.clear();
    }

    /** Reserves {@code count} distinct ephemeral ports simultaneously to avoid reuse collisions. */
    private static int[] freePorts(int count) throws IOException {
        List<ServerSocket> sockets = new ArrayList<>(count);
        int[] ports = new int[count];
        try {
            for (int i = 0; i < count; i++) {
                ServerSocket s = new ServerSocket(0);
                sockets.add(s);
                ports[i] = s.getLocalPort();
            }
        } finally {
            for (ServerSocket s : sockets) {
                s.close();
            }
        }
        return ports;
    }

    /** Handle to a launched child JVM, exposing latches for readiness and optional test pause hooks. */
    private record ChildJvm(Process process, CountDownLatch held) {
    }

    /** Starts one JVM of the desk from its module's classes and classpath, and waits for its ready line. */
    private ChildJvm startJvm(String module, String main, List<String> jvmArgs, List<String> args) throws Exception {
        Path dir = ROOT.resolve(module);
        // a module's test classes ride along, for the crash case's HoldingSpringDesk
        String classpath = dir.resolve("target/classes") + java.io.File.pathSeparator
                + dir.resolve("target/test-classes") + java.io.File.pathSeparator
                + Files.readString(dir.resolve("target/classpath.txt")).trim();
        List<String> command = new ArrayList<>();
        command.add(ProcessHandle.current().info().command().orElse("java"));
        command.add("-Xmx512m");
        command.addAll(jvmArgs);
        command.add("-cp");
        command.add(classpath);
        command.add(main);
        command.addAll(args);
        Process process = new ProcessBuilder(command).redirectError(ProcessBuilder.Redirect.INHERIT).start();
        processes.add(process);
        CountDownLatch ready = new CountDownLatch(1);
        CountDownLatch held = new CountDownLatch(1);
        Thread.ofVirtual().name(module).start(() -> {
            try (BufferedReader out = new BufferedReader(
                    new InputStreamReader(process.getInputStream(), StandardCharsets.UTF_8))) {
                String line;
                while ((line = out.readLine()) != null) {
                    System.out.println("  [" + module + "] " + line);
                    if (line.contains("\"ready\":true")) {
                        ready.countDown();
                    }
                    if (line.contains("\"held\":true")) {
                        held.countDown();
                    }
                }
            } catch (IOException e) {
                // the process ended
            }
        });
        long deadline = System.nanoTime() + Duration.ofSeconds(120).toNanos();
        while (!ready.await(250, TimeUnit.MILLISECONDS)) {
            if (!process.isAlive()) {
                throw new AssertionError(module + " exited with code " + process.exitValue() + " before ready");
            }
            if (System.nanoTime() > deadline) {
                throw new AssertionError(module + " did not become ready within 120s");
            }
        }
        return new ChildJvm(process, held);
    }

    private static void await(BooleanSupplier condition, Duration timeout, String what) throws InterruptedException {
        long deadline = System.nanoTime() + timeout.toNanos();
        while (!condition.getAsBoolean()) {
            if (System.nanoTime() > deadline) {
                throw new AssertionError(what + ": not within " + timeout);
            }
            Thread.sleep(250);
        }
    }

    private JsonNode get(int port, String path) throws Exception {
        HttpResponse<String> r = httpClient.send(
                HttpRequest.newBuilder(URI.create("http://127.0.0.1:" + port + path))
                        .timeout(Duration.ofSeconds(10)).build(),
                HttpResponse.BodyHandlers.ofString());
        assertThat(r.statusCode()).as(path).isEqualTo(200);
        return JSON.readTree(r.body());
    }

    private JsonNode awaitJson(int port, String path, java.util.function.Predicate<JsonNode> check,
                               Duration timeout, String what) throws Exception {
        long deadline = System.nanoTime() + timeout.toNanos();
        AtomicReference<JsonNode> last = new AtomicReference<>();
        while (true) {
            JsonNode body = get(port, path);
            last.set(body);
            if (check.test(body)) {
                return body;
            }
            if (System.nanoTime() > deadline) {
                throw new AssertionError(what + " not within " + timeout + "; last=" + last.get());
            }
            Thread.sleep(250);
        }
    }

    @Test
    @Timeout(300)
    void casesCrossSixFrameworksOnBothDesksAcrossBillingDeliveryRefusePassAndCustomSession() throws Exception {
        int[] ports = freePorts(4);
        int spring = ports[0];
        int micronaut = ports[1];
        int http = ports[2];
        int customerPort = ports[3];

        startJvm("spring-desk", "ai.badmonkey.agentspaces.examples.interop.spring.SpringDesk",
                List.of(), List.of(String.valueOf(spring)));
        startJvm("micronaut-desk", "ai.badmonkey.agentspaces.examples.interop.micronaut.MicronautDesk",
                List.of(), List.of(String.valueOf(micronaut), String.valueOf(spring), String.valueOf(http)));

        try (FleetRuntime peer = FleetRuntime.start(PropertiesLoader.flat(Customer.properties(customerPort, spring)))) {
            // 1. Billing case with card + email PII (redact, 4 turns, signed reasoning, ModelCard, reactive TopicCloud)
            String caseId = "A-100";
            List<FleetCallEvent> calls = new CopyOnWriteArrayList<>();
            Answer billing = Customer.ask(peer, new Ask(caseId, "ana",
                    "I was charged twice for order A-100. My card is 4111 1111 1111 1111; email me at ana@example.com."),
                    Duration.ofSeconds(90), calls::add);

            assertThat(calls).extracting(FleetCallEvent::kind)
                    .contains(FleetCallEvent.Kind.WRITTEN, FleetCallEvent.Kind.COMPLETED);
            assertThat(billing.topic()).isEqualTo("billing");
            assertThat(billing.text()).startsWith("Desk: sorry about the double charge")
                    .contains("to card [card] and will confirm to [email].")
                    .doesNotContain("4111").doesNotContain("ana@example.com")
                    .contains("Billing specialist: a duplicate charge reverses within 3 to 5 business days");
            assertThat(billing.verdict()).isEqualTo("redact: screened against 4 turns of " + Desk.session(caseId));

            // Authorized ModelCard published by ModelServer reached this peer in another process.
            await(() -> !peer.context().group().discovery().find(ModelCard.class, c -> c.name().equals(Desk.MODEL)).isEmpty(),
                    Duration.ofSeconds(30), "the model card on the customer's peer");
            assertThat(peer.context().group().discovery().find(ModelCard.class, c -> c.name().equals(Desk.MODEL)))
                    .singleElement().satisfies(card -> {
                        assertThat(card.serves("chat")).isTrue();
                        assertThat(card.servers()).hasSize(1);
                    });

            // Shared session log holds 4 turns with signed reasoning preserved across Spring and LangChain4j.
            SpaceSessionStore log = new SpaceSessionStore(peer.context().group().space(Desk.CONVERSATIONS),
                    Duration.ofHours(1), 0, "reader");
            await(() -> log.getMessages(Desk.session(caseId)).size() >= 4, Duration.ofSeconds(30), "four turns in log");
            List<ChatMessage> turns = log.getMessages(Desk.session(caseId));
            assertThat(turns).extracting(m -> m.type().name()).containsExactly("USER", "AI", "USER", "AI");
            assertThat(((AiMessage) turns.get(1)).text()).startsWith("Desk:");
            assertThat(((AiMessage) turns.get(3)).text()).startsWith("Billing specialist:").contains("read the 2 earlier turns");
            assertThat(((AiMessage) turns.get(1)).attributes()).containsEntry(SIGNATURE, "sig-desk-model");
            assertThat(((AiMessage) turns.get(3)).attributes()).containsEntry(SIGNATURE, "sig-desk-model");

            // Micronaut serves the history (awaited for JVM 2 replication) and Groovy publishes TopicCloud reactively.
            JsonNode history = awaitJson(http, "/cases/" + caseId + "/history", n -> n.size() == 4,
                    Duration.ofSeconds(30), "Micronaut history converged to 4 turns");
            assertThat(history.get(3).path("text").asText()).startsWith("Billing specialist:");
            assertThat(history.get(1).path("signature").asText()).isEqualTo("sig-desk-model");

            await(() -> !peer.context().group().space(Desk.TOPICS).readAll(Template.of(TopicCloud.class), 10).isEmpty(),
                    Duration.ofSeconds(30), "TopicCloud published reactively into topics space");

            JsonNode cloud = awaitJson(http, "/topics",
                    n -> n.path("conversations").asInt() >= 1 && n.path("words").has("charge"),
                    Duration.ofSeconds(30), "Groovy topic cloud converged");
            assertThat(cloud.path("words").has("refunded")).as(cloud.toString()).isTrue();

            // 2. Documented delivery case (README --case B-7): topic-specific desk & specialist reply, card redacted.
            Answer delivery = Customer.ask(peer, new Ask("B-7", "ana",
                    "My parcel never arrived; card 5500 0000 0000 0004"), Duration.ofSeconds(90), e -> { });
            assertThat(delivery.topic()).isEqualTo("delivery");
            assertThat(delivery.text()).contains("parcel").contains("for card [card]")
                    .contains("Delivery specialist: a replacement parcel ships within 24 hours")
                    .doesNotContain("double charge").doesNotContain("5500");
            assertThat(delivery.verdict()).isEqualTo("redact: screened against 4 turns of case-B-7");

            awaitJson(http, "/topics", n -> n.path("conversations").asInt() >= 2,
                    Duration.ofSeconds(30), "Groovy topic cloud counts both cases");

            // 3. Guardrail refuse branch (draft makes a promise / guarantee).
            Answer refused = Customer.ask(peer, new Ask("C-3", "ana",
                    "Please guarantee a refund for order C-3 today."), Duration.ofSeconds(90), e -> { });
            assertThat(refused.topic()).isEqualTo("billing");
            assertThat(refused.text()).isEqualTo("A colleague will confirm the details with you shortly.");
            assertThat(refused.verdict()).startsWith("refuse: the draft made a promise (guarantee); read 4 turns");

            // 4. Guardrail pass branch + custom caller aspace.session propagation (ID-06).
            String customSession = "custom-acct-D4";
            Answer passed = Customer.ask(peer, new Ask("D-4", "ana",
                    "Please update my account contact preferences."), customSession, Duration.ofSeconds(90), e -> { });
            assertThat(passed.topic()).isEqualTo("account");
            assertThat(passed.text()).contains("account request").contains("Account specialist:");
            assertThat(passed.verdict()).isEqualTo("pass: screened against 4 turns of " + customSession);
            await(() -> log.getMessages(customSession).size() == 4, Duration.ofSeconds(30),
                    "four turns stored under caller's custom aspace.session");

            // 5. The same desk in four lines (Desk.SIMPLE_SERVING) answers a case the same way.
            Answer simple = Customer.ask(peer, Desk.SIMPLE_SERVING, new Ask("E-5", "ana",
                    "I was charged twice for order E-5. Email me at ana@example.com."), Desk.session("E-5"),
                    Duration.ofSeconds(90), e -> { });
            assertThat(simple.topic()).isEqualTo("billing");
            assertThat(simple.text()).startsWith("Desk: sorry about the double charge").contains("to [email].")
                    .doesNotContain("ana@example.com").contains("Billing specialist:");
            assertThat(simple.verdict()).isEqualTo("redact: screened against 4 turns of " + Desk.session("E-5"));
            await(() -> log.getMessages(Desk.session("E-5")).size() == 4, Duration.ofSeconds(30),
                    "the four-line desk's four turns");
        }
    }

    @Test
    @Timeout(300)
    void aReplicaCrashMidRunResumesFromCheckpointWithoutDuplicatingTurns() throws Exception {
        int[] ports = freePorts(5);
        int micronaut = ports[0];
        int http = ports[1];
        int replica1Port = ports[2];
        int replica2Port = ports[3];
        int customerPort = ports[4];

        // Start Micronaut as the group seed (holds Guardrail + replicates checkpoints & conversations).
        startJvm("micronaut-desk", "ai.badmonkey.agentspaces.examples.interop.micronaut.MicronautDesk",
                List.of(), List.of(String.valueOf(micronaut), "0", String.valueOf(http)));
        // Start Spring Replica 1 with a short lease and a pause right after 'consult' checkpoints.
        ChildJvm replica1 = startJvm("spring-desk", "ai.badmonkey.agentspaces.examples.interop.spring.HoldingSpringDesk",
                List.of("-Dinterop.desk.lease=PT5S"),
                List.of(String.valueOf(replica1Port), String.valueOf(micronaut)));

        try (FleetRuntime peer = FleetRuntime.start(PropertiesLoader.flat(Customer.properties(customerPort, micronaut)));
             var callerExec = Executors.newSingleThreadExecutor()) {
            String caseId = "FAILOVER-1";
            Future<Answer> pending = callerExec.submit(() -> Customer.ask(peer,
                    new Ask(caseId, "ana", "I was charged twice for order FAILOVER-1. Email ana@example.com."),
                    Duration.ofSeconds(90), e -> { }));

            // Wait until Replica 1 has completed intake -> classify -> answer -> consult and paused at prepare-draft.
            assertThat(replica1.held().await(90, TimeUnit.SECONDS))
                    .as("replica 1 reached prepare-draft after checkpointing consult").isTrue();

            // Bring up healthy Replica 2, let checkpoints replicate from the group, then kill Replica 1.
            startJvm("spring-desk", "ai.badmonkey.agentspaces.examples.interop.spring.SpringDesk",
                    List.of("-Dinterop.desk.lease=PT5S"),
                    List.of(String.valueOf(replica2Port), String.valueOf(micronaut)));
            Thread.sleep(2000);
            replica1.process().destroyForcibly();
            replica1.process().waitFor(10, TimeUnit.SECONDS);

            // Replica 2 takes over after the 5 s lease lapses, resumes after consult, runs guard -> finish.
            Answer answer = pending.get(90, TimeUnit.SECONDS);
            assertThat(answer.topic()).isEqualTo("billing");
            assertThat(answer.text()).contains("to [email].").doesNotContain("ana@example.com")
                    .contains("Billing specialist:");
            assertThat(answer.verdict()).isEqualTo("redact: screened against 4 turns of " + Desk.session(caseId));

            // Proves answer and consult did NOT re-run on Replica 2: exactly 4 turns (not 8) in the session log.
            SpaceSessionStore log = new SpaceSessionStore(peer.context().group().space(Desk.CONVERSATIONS),
                    Duration.ofHours(1), 0, "reader");
            await(() -> log.getMessages(Desk.session(caseId)).size() >= 4, Duration.ofSeconds(30), "four turns");
            assertThat(log.getMessages(Desk.session(caseId))).hasSize(4);
        }
    }
}
