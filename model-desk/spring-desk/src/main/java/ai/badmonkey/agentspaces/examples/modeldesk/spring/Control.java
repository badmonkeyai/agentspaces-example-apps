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

package ai.badmonkey.agentspaces.examples.modeldesk.spring;

import ai.badmonkey.agentspaces.constraints.ConstraintGate;
import ai.badmonkey.agentspaces.examples.modeldesk.wire.Desk;
import ai.badmonkey.agentspaces.spring.ConstraintGates;
import ai.badmonkey.agentspaces.springai.agent.FleetAgentServer;
import ai.badmonkey.agentspaces.springai.agent.FleetRulesFeature;
import ai.badmonkey.agentspaces.springai.guardrail.FleetGuardrails;
import ai.badmonkey.agentspaces.springai.model.ModelServer;
import org.springframework.context.ConfigurableApplicationContext;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.time.Duration;
import java.util.stream.Collectors;

/**
 * The demo's control line on a Spring JVM's stdin, one JSON line per answer. It is how the demo and the fleet test
 * drive moments 2 and 3; the desk itself does not need it.
 * <ul>
 *   <li>{@code leave}, {@code rejoin}: the model server withdraws its cards and stops taking (the call in hand
 *       finishing), or publishes them again (JVM 2 only);</li>
 *   <li>{@code desk-leave}, {@code desk-rejoin}: the desk replica's served agent does the same;</li>
 *   <li>{@code rules}: the rule book versions this JVM's desk gate holds;</li>
 *   <li>{@code refusals}: what the desk's rules feature refused (by kind) and its guardrails' outcomes;</li>
 *   <li>{@code steps <run>}: the run's steps on this replica (the run tree), one JSON line each.</li>
 * </ul>
 */
final class Control {

    private Control() {
    }

    /**
     * Listens on stdin.
     *
     * @param models  JVM 2's model server, or null on a JVM without one
     * @param desk    the desk replica's application
     * @param replica {@code a} or {@code b}
     */
    static void listen(ModelServer models, ConfigurableApplicationContext desk, String replica) {
        FleetAgentServer server = desk.getBean(FleetAgentServer.class);
        ConstraintGates gates = desk.getBean(ConstraintGates.class);
        Thread.ofVirtual().name("control").start(() -> {
            try (BufferedReader in = new BufferedReader(new InputStreamReader(System.in))) {
                String line;
                while ((line = in.readLine()) != null) {
                    String command = line.trim();
                    if ((command.equals("leave") || command.equals("rejoin")) && models == null) {
                        System.out.println("{\"error\":\"no model server in this JVM\"}");
                        continue;
                    }
                    switch (command) {
                        case "leave" -> {
                            boolean drained = models.leave();
                            System.out.println("{\"left\":true,\"drained\":" + drained + ",\"leaves\":" + models.leaves() + "}");
                        }
                        case "rejoin" -> {
                            models.rejoin();
                            System.out.println("{\"rejoined\":true,\"rejoins\":" + models.rejoins() + "}");
                        }
                        case "desk-leave" -> {
                            boolean drained = server.leave(Desk.SERVING, Duration.ofSeconds(30));
                            System.out.println("{\"deskLeft\":\"" + replica + "\",\"drained\":" + drained + "}");
                        }
                        case "desk-rejoin" -> {
                            server.rejoin(Desk.SERVING);
                            System.out.println("{\"deskRejoined\":\"" + replica + "\"}");
                        }
                        case "rules" -> System.out.println("{\"rules\":\"" + replica + "\",\"versions\":\""
                                + versions(gates.gate(Desk.GROUP)) + "\"}");
                        case "refusals" -> {
                            FleetRulesFeature rules = desk.getBeanProvider(FleetRulesFeature.class).getIfAvailable();
                            System.out.println("{\"refusals\":\"" + replica + "\",\"rules\":\""
                                    + (rules == null ? "off" : rules.refused()) + "\",\"guardrails\":\""
                                    + desk.getBean(FleetGuardrails.class).outcomes() + "\"}");
                        }
                        case String c when c.startsWith("steps ") -> {
                            String run = c.substring("steps ".length()).trim();
                            for (RunSteps.Step step : desk.getBean(RunSteps.class).of(run)) {
                                System.out.println("{\"steps\":\"" + replica + "\",\"run\":\"" + run + "\",\"step\":" + step + "}");
                            }
                            System.out.println("{\"stepsEnd\":\"" + replica + "\",\"run\":\"" + run + "\"}");
                        }
                        default -> {
                        }
                    }
                }
            } catch (IOException e) {
                // stdin closed: no more commands
            }
        });
    }

    /** The gate's books as {@code book=version}, comma-separated. */
    static String versions(ConstraintGate gate) {
        return gate.loaded().stream().map(v -> v.vocabulary().book() + "=" + v.vocabulary().version()).sorted()
                .collect(Collectors.joining(","));
    }
}
