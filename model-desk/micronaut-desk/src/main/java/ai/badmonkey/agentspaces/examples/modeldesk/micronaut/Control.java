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

package ai.badmonkey.agentspaces.examples.modeldesk.micronaut;

import ai.badmonkey.agentspaces.examples.modeldesk.wire.Desk;
import ai.badmonkey.agentspaces.micronaut.RulesGates;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.util.stream.Collectors;

/**
 * The demo's control line on this JVM's stdin: {@code rules} answers the rule book versions the tools peer's gate
 * holds, so the demo and the fleet test know when a new book is in force (moment 3). The tools do not need it.
 */
final class Control {

    private Control() {
    }

    static void listen(RulesGates gates) {
        Thread.ofVirtual().name("control").start(() -> {
            try (BufferedReader in = new BufferedReader(new InputStreamReader(System.in))) {
                String line;
                while ((line = in.readLine()) != null) {
                    if (line.trim().equals("rules")) {
                        String versions = gates.gate(Desk.GROUP).loaded().stream()
                                .map(v -> v.vocabulary().book() + "=" + v.vocabulary().version()).sorted()
                                .collect(Collectors.joining(","));
                        System.out.println("{\"rules\":\"tools\",\"versions\":\"" + versions + "\"}");
                    }
                }
            } catch (IOException e) {
                // stdin closed: no more commands
            }
        });
    }
}
