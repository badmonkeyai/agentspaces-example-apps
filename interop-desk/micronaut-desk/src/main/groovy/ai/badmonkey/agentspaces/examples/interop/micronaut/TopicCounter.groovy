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
import ai.badmonkey.agentspaces.api.space.SpaceEvent
import ai.badmonkey.agentspaces.api.space.Subscription
import ai.badmonkey.agentspaces.api.space.TakenEntry
import ai.badmonkey.agentspaces.api.space.Template
import ai.badmonkey.agentspaces.examples.interop.wire.Desk.TopicCloud
import ai.badmonkey.agentspaces.groovy.models.Sessions
import ai.badmonkey.agentspaces.springai.model.wire.SessionEventRecord
import ai.badmonkey.agentspaces.springai.model.wire.SessionRecord
import ai.badmonkey.agentspaces.springai.model.wire.WireMessage
import ai.badmonkey.agentspaces.springai.model.wire.WirePart
import groovy.transform.CompileStatic

import java.time.Duration
import java.util.Locale
import java.util.Optional
import java.util.concurrent.atomic.AtomicBoolean

/**
 * The topic cloud, in Groovy: the words used most across every conversation in the fleet's session log, read through
 * agentspaces-groovy's framework-free {@link Sessions}, whichever framework wrote each turn.
 *
 * <p>{@link #cloud()} is read-only (safe for HTTP {@code GET}). A subscription on {@code conversations} refreshes and
 * supersedes the single live {@link TopicCloud} entry in the {@code topics} space whenever new turns arrive.
 */
@CompileStatic
class TopicCounter implements AutoCloseable {

    static final Set<String> STOP = ['that', 'this', 'with', 'your', 'have', 'from', 'will', 'were', 'what', 'about',
                                     'should', 'expect', 'earlier', 'turns', 'case', 'read', 'customer', 'within',
                                     'billing', 'specialist', 'desk'] as Set

    private final Space conversations
    private final Space topics
    private final Sessions sessions
    private final Subscription subscription
    private final AtomicBoolean dirty = new AtomicBoolean()
    private final AtomicBoolean publishing = new AtomicBoolean()
    private volatile boolean closed

    TopicCounter(Space conversations, Space topics) {
        this.conversations = conversations
        this.topics = topics
        this.sessions = Sessions.over(conversations)
        this.subscription = conversations.notify(Template.of(SessionEventRecord),
                { SpaceEvent<SessionEventRecord> event ->
                    if (event.kind() == SpaceEvent.Kind.WRITTEN) {
                        schedulePublish()
                    }
                }, Lease.of(Duration.ofHours(24)))
    }

    /** Counts the words of every conversation now and keeps the twenty most used; read-only. */
    TopicCloud cloud() {
        List<String> ids = conversations.readAll(Template.of(SessionRecord), 10_000)
                .collect { it.sessionId() }.unique()
        Map<String, Integer> counts = [:]
        ids.each { String id ->
            sessions[id].messages.each { WireMessage m ->
                words(messageText(m)).each { counts[it] = (counts[it] ?: 0) + 1 }
            }
        }
        Map<String, Integer> top = counts.sort { -it.value }.take(20)
        new TopicCloud(top, ids.size(), System.currentTimeMillis())
    }

    /** Recomputes and publishes the latest cloud into {@code topics}, superseding any earlier entry. */
    TopicCloud publishCloud() {
        TopicCloud latest = cloud()
        Optional<TakenEntry<TopicCloud>> old
        while ((old = topics.take(Template.of(TopicCloud), Lease.of(Duration.ofSeconds(10)), Duration.ZERO)).isPresent()) {
            topics.complete(old.get())
        }
        topics.write(latest, Lease.of(Duration.ofMinutes(5)))
        latest
    }

    private void schedulePublish() {
        if (closed) {
            return
        }
        dirty.set(true)
        if (publishing.compareAndSet(false, true)) {
            Thread.ofVirtual().name('topic-counter-publish').start {
                try {
                    while (!closed && dirty.getAndSet(false)) {
                        try {
                            publishCloud()
                        } catch (RuntimeException e) {
                            if (!closed) {
                                System.getLogger(TopicCounter.name).log(System.Logger.Level.WARNING,
                                        'topic-counter publish failed', e)
                            }
                        }
                    }
                } finally {
                    publishing.set(false)
                    if (!closed && dirty.get()) {
                        schedulePublish()
                    }
                }
            }
        }
    }

    /** Extracts text from flat {@code text()} or structured text {@code parts()}. */
    static String messageText(WireMessage message) {
        if (message == null) {
            return ''
        }
        if (message.text() != null && !message.text().isEmpty()) {
            return message.text()
        }
        if (message.parts() == null || message.parts().isEmpty()) {
            return ''
        }
        message.parts().findAll { WirePart p -> p.text() != null && !p.text().isEmpty() }
                .collect { WirePart p -> p.text() }.join(' ')
    }

    /** The words of a turn worth counting: four letters or more, not a number, not a stop word. */
    static List<String> words(String text) {
        (text ?: '').toLowerCase(Locale.ROOT).split(/[^a-z]+/)
                .findAll { String w -> w.size() >= 4 && !STOP.contains(w) } as List<String>
    }

    @Override
    void close() {
        closed = true
        subscription.close()
    }
}
