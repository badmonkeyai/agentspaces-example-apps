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
package ai.badmonkey.agentspaces.examples.interop.spring;

import ai.badmonkey.agentspaces.springai.agent.FleetAgentServer;
import org.springframework.ai.agent.graph.NodeInterceptor;
import org.springframework.beans.factory.config.BeanPostProcessor;
import org.springframework.boot.builder.SpringApplicationBuilder;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.time.Duration;
import java.util.concurrent.atomic.AtomicBoolean;

/**
 * The Spring JVM for the fleet test's crash case: the desk as {@link SpringDesk} runs it, plus a node interceptor that
 * holds the first case before the graph desk's {@code prepare-draft} step, after {@code consult} has checkpointed,
 * until the test kills this replica. It prints {@code {"held":true}} when it holds. Test code only: the desk itself
 * knows nothing about it.
 */
public final class HoldingSpringDesk {

    private HoldingSpringDesk() {
    }

    /** {@code HoldingSpringDesk <port> <seed port>}. */
    public static void main(String[] args) throws InterruptedException {
        int port = Integer.parseInt(args[0]);
        int seed = Integer.parseInt(args[1]);
        new SpringApplicationBuilder(SpringDesk.SpringDeskApp.class, Hold.class)
                .properties(SpringDesk.properties(port, seed))
                .run("--embabel.models.default-llm=" + SpringDesk.FLEET_LLM);
        System.out.println("{\"ready\":true,\"jvm\":\"spring\",\"port\":" + port + "}");
        Thread.currentThread().join();
    }

    /** Adds the holding interceptor to every served agent's pipeline. */
    @Configuration(proxyBeanMethods = false)
    static class Hold {

        @Bean
        static BeanPostProcessor holdBeforePrepareDraft() {
            AtomicBoolean held = new AtomicBoolean();
            NodeInterceptor hold = (joinpoint, node, input, context) -> {
                if (node.getName().equals("prepare-draft") && held.compareAndSet(false, true)) {
                    System.out.println("{\"held\":true}");
                    try {
                        Thread.sleep(Duration.ofMinutes(10));
                    } catch (InterruptedException e) {
                        Thread.currentThread().interrupt();
                        throw new IllegalStateException("replica stopped mid-case", e);
                    }
                }
                return joinpoint.proceed(node, input, context);
            };
            return new BeanPostProcessor() {
                @Override
                public Object postProcessAfterInitialization(Object bean, String name) {
                    if (bean instanceof FleetAgentServer server) {
                        server.feature(() -> pipeline -> pipeline.installInterceptor(hold));
                    }
                    return bean;
                }
            };
        }
    }
}
