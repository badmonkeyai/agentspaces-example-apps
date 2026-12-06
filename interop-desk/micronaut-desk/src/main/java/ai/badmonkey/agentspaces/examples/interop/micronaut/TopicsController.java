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
package ai.badmonkey.agentspaces.examples.interop.micronaut;

import ai.badmonkey.agentspaces.examples.interop.wire.Desk.TopicCloud;
import io.micronaut.http.annotation.Controller;
import io.micronaut.http.annotation.Get;

/** The topic cloud the Groovy counter keeps, served by Micronaut. */
@Controller("/topics")
public class TopicsController {

    private final TopicCounter counter;

    public TopicsController(TopicCounter counter) {
        this.counter = counter;
    }

    @Get
    public TopicCloud topics() {
        return counter.cloud();
    }
}
