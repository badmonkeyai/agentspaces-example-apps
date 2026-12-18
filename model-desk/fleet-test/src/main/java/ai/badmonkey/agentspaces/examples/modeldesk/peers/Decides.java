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
package ai.badmonkey.agentspaces.examples.modeldesk.peers;

/**
 * Whoever decides a refund over the limit, as the rule names it: the refund desk (a desk of people, {@link Approver}),
 * or a holder of the refund role in a warranted group ({@link RoleApprover}; srad/springai-callback-updates.md §10.16).
 */
public interface Decides extends AutoCloseable {

    /** The approver the rule names: the desk's card id, or {@code role:<name>}. */
    String approver();

    /** How many questions it has been asked so far. */
    int askedCount();

    @Override
    void close();
}
