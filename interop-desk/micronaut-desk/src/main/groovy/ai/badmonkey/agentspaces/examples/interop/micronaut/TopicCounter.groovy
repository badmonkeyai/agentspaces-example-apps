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
package ai.badmonkey.agentspaces.examples.interop.micronaut

import ai.badmonkey.agentspaces.api.space.Lease
import ai.badmonkey.agentspaces.api.space.Space
import ai.badmonkey.agentspaces.api.space.Template
import ai.badmonkey.agentspaces.examples.interop.wire.Desk.TopicCloud
import ai.badmonkey.agentspaces.groovy.models.Sessions
import ai.badmonkey.agentspaces.springai.model.wire.SessionRecord
import ai.badmonkey.agentspaces.springai.model.wire.WireMessage
import groovy.transform.CompileStatic

import java.time.Duration

/**
 * The topic cloud, in Groovy: the words used most across every conversation in the fleet's session log, read through
 * agentspaces-groovy's framework-free {@link Sessions}, whichever framework wrote each turn. The latest cloud is also
 * written to the {@code topics} space, so any member of the group can read it.
 */
@CompileStatic
class TopicCounter {

    static final Set<String> STOP = ['that', 'this', 'with', 'your', 'have', 'from', 'will', 'were', 'what', 'about',
                                     'should', 'expect', 'earlier', 'turns', 'case', 'read', 'customer', 'within',
                                     'billing', 'specialist', 'desk'] as Set

    private final Space conversations
    private final Space topics
    private final Sessions sessions

    TopicCounter(Space conversations, Space topics) {
        this.conversations = conversations
        this.topics = topics
        this.sessions = Sessions.over(conversations)
    }

    /** Counts the words of every conversation now, keeps the twenty most used, and publishes the cloud. */
    TopicCloud cloud() {
        List<String> ids = conversations.readAll(Template.of(SessionRecord), 10_000)
                .collect { it.sessionId() }.unique()
        Map<String, Integer> counts = [:]
        ids.each { String id ->
            sessions[id].messages.each { WireMessage m -> words(m.text()).each { counts[it] = (counts[it] ?: 0) + 1 } }
        }
        Map<String, Integer> top = counts.sort { -it.value }.take(20)
        TopicCloud cloud = new TopicCloud(top, ids.size(), System.currentTimeMillis())
        topics.write(cloud, Lease.of(Duration.ofMinutes(1)))
        cloud
    }

    /** The words of a turn worth counting: four letters or more, not a number, not a stop word. */
    static List<String> words(String text) {
        (text ?: '').toLowerCase().split(/[^a-z]+/).findAll { String w -> w.size() >= 4 && !STOP.contains(w) } as List<String>
    }
}
