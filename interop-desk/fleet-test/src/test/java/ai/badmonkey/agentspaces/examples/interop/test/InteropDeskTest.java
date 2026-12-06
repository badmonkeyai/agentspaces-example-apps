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
import ai.badmonkey.agentspaces.api.space.Lease;
import ai.badmonkey.agentspaces.api.space.SpaceEvent;
import ai.badmonkey.agentspaces.api.space.Template;
import ai.badmonkey.agentspaces.examples.interop.customer.Customer;
import ai.badmonkey.agentspaces.examples.interop.wire.Desk;
import ai.badmonkey.agentspaces.examples.interop.wire.Desk.Answer;
import ai.badmonkey.agentspaces.examples.interop.wire.Desk.Ask;
import ai.badmonkey.agentspaces.langchain4j.memory.SpaceSessionStore;
import ai.badmonkey.agentspaces.runtime.FleetRuntime;
import ai.badmonkey.agentspaces.runtime.PropertiesLoader;
import ai.badmonkey.agentspaces.springai.agent.FleetCallEvent;
import ai.badmonkey.agentspaces.springai.model.wire.ModelRequest;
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
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.function.BooleanSupplier;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * The interop desk end to end (PLAN.md): the Spring JVM (Spring AI Agent, Embabel, LangChain4j, the model server) and
 * the Micronaut JVM (the history, the Groovy topic cloud, the Clojure guardrail) as their own processes, one case
 * through all six frameworks. A customer peer, joined here, calls the desk in the case's session; the answer was
 * classified by Embabel, written by the desk and the LangChain4j specialist, and screened by the Clojure guardrail; the
 * conversation is one log every framework wrote to and read; Micronaut serves it, and Groovy counts its words.
 */
class InteropDeskTest {

    private static final Path ROOT = Path.of("").toAbsolutePath().getParent();
    private static final String SIGNATURE = ai.badmonkey.agentspaces.langchain4j.model.WireMapping.PAYLOAD_PREFIX
            + "anthropic.signature";
    private static final ObjectMapper JSON = new ObjectMapper();
    private final List<Process> processes = new ArrayList<>();

    @AfterEach
    void stop() {
        for (Process p : processes) {
            p.destroy();
        }
        for (Process p : processes) {
            try {
                if (!p.waitFor(10, TimeUnit.SECONDS)) {
                    p.destroyForcibly();
                }
            } catch (InterruptedException e) {
                p.destroyForcibly();
            }
        }
    }

    private static int freePort() throws IOException {
        try (ServerSocket s = new ServerSocket(0)) {
            return s.getLocalPort();
        }
    }

    /** Starts one JVM of the desk from its module's classes and classpath, and waits for its ready line. */
    private void startJvm(String module, String main, List<String> args) throws Exception {
        Path dir = ROOT.resolve(module);
        String classpath = dir.resolve("target/classes") + java.io.File.pathSeparator
                + Files.readString(dir.resolve("target/classpath.txt")).trim();
        List<String> command = new ArrayList<>(List.of(ProcessHandle.current().info().command().orElse("java"),
                "-cp", classpath, main));
        command.addAll(args);
        Process process = new ProcessBuilder(command).redirectError(ProcessBuilder.Redirect.INHERIT).start();
        processes.add(process);
        CountDownLatch ready = new CountDownLatch(1);
        Thread.ofVirtual().name(module).start(() -> {
            try (BufferedReader out = new BufferedReader(new InputStreamReader(process.getInputStream(), StandardCharsets.UTF_8))) {
                String line;
                while ((line = out.readLine()) != null) {
                    System.out.println("  [" + module + "] " + line);
                    if (line.contains("\"ready\":true")) {
                        ready.countDown();
                    }
                }
            } catch (IOException e) {
                // the process ended
            }
        });
        assertThat(ready.await(120, TimeUnit.SECONDS)).as(module + " is ready").isTrue();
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

    private static JsonNode get(int port, String path) throws Exception {
        HttpResponse<String> r = HttpClient.newHttpClient().send(HttpRequest.newBuilder(URI.create("http://127.0.0.1:" + port + path))
                .timeout(Duration.ofSeconds(10)).build(), HttpResponse.BodyHandlers.ofString());
        assertThat(r.statusCode()).as(path).isEqualTo(200);
        return JSON.readTree(r.body());
    }

    @Test
    @Timeout(300)
    void oneCaseCrossesSixFrameworksInTwoJvmsAndOneConversation() throws Exception {
        int spring = freePort();
        int micronaut = freePort();
        int http = freePort();
        startJvm("spring-desk", "ai.badmonkey.agentspaces.examples.interop.spring.SpringDesk", List.of(String.valueOf(spring)));
        startJvm("micronaut-desk", "ai.badmonkey.agentspaces.examples.interop.micronaut.MicronautDesk",
                List.of(String.valueOf(micronaut), String.valueOf(spring), String.valueOf(http)));

        try (FleetRuntime peer = FleetRuntime.start(PropertiesLoader.flat(Customer.properties(freePort(), spring)))) {
            // Every model request written to the group, as this peer sees it: which model it asked for
            List<String> requested = new java.util.concurrent.CopyOnWriteArrayList<>();
            peer.context().group().space(Desk.MODELS).notify(Template.of(ModelRequest.class),
                    (SpaceEvent<ModelRequest> event) -> {
                        if (event.kind() == SpaceEvent.Kind.WRITTEN) {
                            requested.add(event.entry().model());
                        }
                    }, Lease.of(Duration.ofMinutes(5)));

            String caseId = "A-100";
            List<FleetCallEvent> calls = new java.util.concurrent.CopyOnWriteArrayList<>();
            Answer answer = Customer.ask(peer, new Ask(caseId, "ana", "I was charged twice for order A-100. My card is "
                    + "4111 1111 1111 1111; email me at ana@example.com."), Duration.ofSeconds(90), calls::add);

            // the call's progress came through Spring AI Agent's event stream (a stream-source Source)
            assertThat(calls).extracting(FleetCallEvent::kind)
                    .contains(FleetCallEvent.Kind.WRITTEN, FleetCallEvent.Kind.COMPLETED);

            // Embabel classified it; the desk and LangChain4j wrote it; Clojure screened it
            assertThat(answer.topic()).isEqualTo("billing");
            assertThat(answer.text()).startsWith("Desk: sorry about the double charge")
                    .contains("to card [card] and will confirm to [email].").doesNotContain("4111").doesNotContain("ana@example.com")
                    .contains("Billing specialist: a duplicate charge reverses within 3 to 5 business days");
            assertThat(answer.verdict()).startsWith("redact: screened against").contains(Desk.session(caseId));

            // The model server's card reached this peer, in another process; every caller asked for the model it names
            await(() -> !peer.context().group().discovery().find(ModelCard.class, c -> c.name().equals(Desk.MODEL)).isEmpty(),
                    Duration.ofSeconds(30), "the model card on the customer's peer");
            assertThat(peer.context().group().discovery().find(ModelCard.class, c -> c.name().equals(Desk.MODEL)))
                    .singleElement().satisfies(card -> {
                        assertThat(card.serves("chat")).isTrue();
                        assertThat(card.servers()).hasSize(1);
                    });
            await(() -> requested.size() >= 3, Duration.ofSeconds(10), "three model requests seen");
            assertThat(requested).as("Embabel's, the desk's and LangChain4j's requests")
                    .hasSize(3).containsOnly(Desk.MODEL);

            // One conversation in the fleet's log: the desk's turn and the specialist's, the model's signed reasoning kept
            SpaceSessionStore log = new SpaceSessionStore(peer.context().group().space(Desk.CONVERSATIONS), Duration.ofHours(1), 0, "reader");
            await(() -> log.getMessages(Desk.session(caseId)).size() >= 4, Duration.ofSeconds(30), "four turns in the log");
            List<ChatMessage> turns = log.getMessages(Desk.session(caseId));
            assertThat(turns).extracting(m -> m.type().name()).containsExactly("USER", "AI", "USER", "AI");
            assertThat(((AiMessage) turns.get(1)).text()).startsWith("Desk:");
            assertThat(((AiMessage) turns.get(3)).text()).startsWith("Billing specialist:").contains("read the 2 earlier turns");
            assertThat(((AiMessage) turns.get(1)).attributes()).containsEntry(SIGNATURE, "sig-desk-model");
            assertThat(((AiMessage) turns.get(3)).attributes()).containsEntry(SIGNATURE, "sig-desk-model");

            // Micronaut serves the history; Groovy counts the words of every conversation
            JsonNode history = get(http, "/cases/" + caseId + "/history");
            assertThat(history).hasSize(4);
            assertThat(history.get(3).path("text").asText()).startsWith("Billing specialist:");
            assertThat(history.get(1).path("signature").asText()).isEqualTo("sig-desk-model");
            JsonNode cloud = get(http, "/topics");
            assertThat(cloud.path("conversations").asInt()).isGreaterThanOrEqualTo(1);
            assertThat(cloud.path("words").has("charge")).as(cloud.toString()).isTrue();
            assertThat(cloud.path("words").has("refunded")).as(cloud.toString()).isTrue();
        }
    }
}
