/*
 * Copyright 2026 Bad Monkey, Inc.
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *     http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */
package ai.badmonkey.agentspaces.examples.jev;

import ai.badmonkey.agentspaces.agent.reduce.Reductions;
import ai.badmonkey.agentspaces.api.space.Space;
import ai.badmonkey.agentspaces.api.space.Template;
import ai.badmonkey.agentspaces.examples.jev.Support.BillingReceipt;
import ai.badmonkey.agentspaces.examples.jev.Support.DepartmentQuality;
import ai.badmonkey.agentspaces.examples.jev.Support.EscalationDecision;
import ai.badmonkey.agentspaces.examples.jev.Support.GaveUp;
import ai.badmonkey.agentspaces.examples.jev.Support.Judgment;
import ai.badmonkey.agentspaces.examples.jev.Support.Reply;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.TreeSet;

/**
 * The console peer's view of the ledger: every verdict, reply, decision, receipt, and score
 * in the verdicts space, each with the agent that signed it. Nothing here is special to the
 * console; any peer, or a Python or TypeScript client, reads the same records.
 */
public final class Ledger {

    private final Space verdicts;

    public Ledger(Space verdicts) {
        this.verdicts = Objects.requireNonNull(verdicts, "verdicts");
    }

    /**
     * One line per signed record, each ending with its issuer. A department's score is one line,
     * its newest accumulator, even while a reduce step is handing over to its successor.
     */
    public List<String> lines() {
        List<String> lines = new ArrayList<>();
        verdicts.readAllEntries(Template.of(Judgment.class), 100).forEach(e -> lines.add(String.format(Locale.ROOT,
                "judgment  %s attempt %d: urgency %.2f, %s (%.2f), frustration %.1f %s, %s%s%s",
                e.value().ticketId(), e.value().attempt(), e.value().urgency(), e.value().department(),
                e.value().departmentConfidence(), e.value().frustration(), e.value().frustrationLabel(),
                e.value().passed() ? "PASSED" : "FAILED",
                // The judge's feedback says why a draft failed; it is what the retry ticket carries.
                e.value().passed() || e.value().feedback() == null || e.value().feedback().isBlank() ? ""
                        : " (" + e.value().feedback().strip().replace('\n', ' ') + ")",
                by(e))));
        verdicts.readAllEntries(Template.of(Reply.class), 100).forEach(e -> lines.add(
                "reply     " + e.value().ticketId() + " attempt " + e.value().attempt() + " to " + e.value().department()
                        + ": " + e.value().reply() + by(e)));
        verdicts.readAllEntries(Template.of(GaveUp.class), 100).forEach(e -> lines.add(
                "gave up   " + e.value().ticketId() + " after " + e.value().attempts() + " attempts" + by(e)));
        verdicts.readAllEntries(Template.of(EscalationDecision.class), 100).forEach(e -> lines.add(
                "council   " + e.value().ticketId() + ": " + e.value().decision() + " " + e.value().tally() + by(e)));
        verdicts.readAllEntries(Template.of(BillingReceipt.class), 100).forEach(e -> lines.add(
                "receipt   " + e.value().ticketId() + ": " + e.value().action() + " by " + e.value().handledBy()
                        + " at commit " + e.value().commitIndex() + by(e)));
        // One score per department: between a successor's write and its predecessor's retirement a
        // reduce shows two accumulators, and Reductions.current returns the newer.
        new TreeSet<>(verdicts.readAll(Template.of(DepartmentQuality.class), 100).stream()
                .map(DepartmentQuality::department).toList()).forEach(department ->
                Reductions.current(verdicts, DepartmentQuality.class, Quality.NAME, department).ifPresent(e -> lines.add(
                        String.format(Locale.ROOT, "quality   %s: %d judged, %d passed, mean frustration %.2f%s",
                                e.value().department(), e.value().judged(), e.value().passed(),
                                e.value().judged() == 0 ? 0.0 : e.value().frustrationSum() / e.value().judged(),
                                by(e)))));
        return lines;
    }

    private static String by(Space.Entry<?> entry) {
        return " · by " + entry.issuer().localName() + "@" + entry.issuer().peer().display()
                + " (" + entry.attestation() + ")";
    }
}
