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
package ai.badmonkey.agentspaces.examples.rerank;

import ai.badmonkey.agentspaces.runtime.FleetRuntime;
import ai.badmonkey.agentspaces.runtime.PropertiesLoader;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.net.ServerSocket;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * One peer of the {@code rerank-desk} group: its own port, the founding text,
 * and the three spaces the example uses. Every link between peers is TLS
 * (the default {@code mtls} profile), even on one laptop.
 */
public final class Fleet {

    /** Model and scoring requests, their answers, and the scorers' standing offers. */
    public static final String MODELS = "model-requests";
    /** The guardrail policy: newest version wins, read by every scorer per batch. */
    public static final String POLICY = "policy";
    /** What the guardrails found, written by the scorer peers, read anywhere. */
    public static final String FINDINGS = "findings";

    private Fleet() {
    }

    public static FleetRuntime start(int port, int seedPort) {
        Map<String, Object> props = new LinkedHashMap<>();
        props.put("agentspaces.bind", "127.0.0.1:" + port);
        props.put("agentspaces.groups[0].name", "rerank-desk");
        props.put("agentspaces.groups[0].founding", "decision-rerank-example-v1");
        int i = 0;
        for (String space : List.of(MODELS, POLICY, FINDINGS)) {
            props.put("agentspaces.groups[0].spaces[" + i + "].name", space);
            props.put("agentspaces.groups[0].spaces[" + i + "].settle-window-millis", "100");
            i++;
        }
        if (seedPort > 0) {
            props.put("agentspaces.groups[0].seeds[0]", "127.0.0.1:" + seedPort);
        }
        return FleetRuntime.start(PropertiesLoader.flat(props));
    }

    public static int freePort() {
        try (ServerSocket socket = new ServerSocket(0)) {
            return socket.getLocalPort();
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }
}
