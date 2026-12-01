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

/**
 * The records that travel through the fleet, and the spaces they travel through. Every
 * record is a plain Java record so the canonical CBOR codec carries it unchanged, and every
 * one of them carries the ticket id, which is the key every stage joins on.
 */
public final class Support {

    /** The group every peer joins. */
    public static final String GROUP = "jev-fleet";

    /** Customer messages waiting for a draft; taken under a lease. */
    public static final String INBOX = "inbox";
    /** Drafts waiting for judgment. */
    public static final String DRAFTS = "drafts";
    /** The ledger: judgments, approved replies, escalation decisions, receipts, running scores. */
    public static final String VERDICTS = "verdicts";
    /** The council's proposals and signed ballots. */
    public static final String COUNCIL = "council";
    /** Billing cases, taken exactly once through the ordered log. */
    public static final String BILLING = "billing";
    /** Model requests from the drafters to the model server. */
    public static final String MODEL_REQUESTS = "model-requests";

    /** How many drafts a ticket gets before the fleet stops retrying. */
    public static final int MAX_ATTEMPTS = 2;

    /** A frustration score at or above this level puts the ticket to the council. */
    public static final double VERY_ANGRY = 1.5;

    private Support() {
    }

    /**
     * A customer message waiting for a reply.
     *
     * @param ticketId the ticket
     * @param customer the customer's name
     * @param message  what the customer wrote
     * @param attempt  1 for the first draft, 2 for the retry the judge asked for
     * @param feedback the judge's feedback on the previous draft, empty on the first attempt
     */
    public record Ticket(String ticketId, String customer, String message, int attempt, String feedback) {
    }

    /**
     * A drafted reply, waiting for judgment.
     *
     * @param ticketId  the ticket
     * @param customer  the customer's name
     * @param message   what the customer wrote
     * @param reply     the draft
     * @param attempt   which attempt produced it
     * @param draftedBy the drafter peer
     */
    public record Draft(String ticketId, String customer, String message, String reply, int attempt,
                        String draftedBy) {
    }

    /**
     * What Jev said about one draft: three typed questions over the customer's message and the
     * judge's verdict on the reply. A signed, leased record any peer can read.
     *
     * @param ticketId             the ticket
     * @param attempt              which draft was judged
     * @param urgency              the Noul truth value for urgency, 0 to 1
     * @param department           the Choice: billing, technical, or sales
     * @param departmentConfidence the Choice's confidence
     * @param frustration          the Score on the Calm, Frustrated, Very angry rubric, 0 to 2
     * @param frustrationLabel     the nearest rubric level
     * @param passed               whether the draft passed the judge's criteria
     * @param summary              the verdict summary, one outcome per criterion
     * @param feedback             the feedback a failed draft carries into the retry
     * @param judgedBy             the judge peer
     */
    public record Judgment(String ticketId, int attempt, double urgency, String department,
                           double departmentConfidence, double frustration, String frustrationLabel,
                           boolean passed, String summary, String feedback, String judgedBy) {
    }

    /**
     * A reply the judge approved, ready to send.
     *
     * @param ticketId   the ticket
     * @param customer   the customer's name
     * @param reply      the approved text
     * @param attempt    which attempt passed
     * @param department where Jev routed it
     */
    public record Reply(String ticketId, String customer, String reply, int attempt, String department) {
    }

    /**
     * A ticket whose draft failed every allowed attempt; a person has to write this one.
     *
     * @param ticketId the ticket
     * @param customer the customer's name
     * @param attempts how many drafts were judged
     * @param feedback the last feedback
     */
    public record GaveUp(String ticketId, String customer, int attempts, String feedback) {
    }

    /**
     * One element of the running quality score: a judged draft, by department.
     *
     * @param department  the department Jev chose
     * @param ticketId    the ticket
     * @param attempt     which draft
     * @param passed      whether it passed
     * @param frustration the customer's frustration score
     */
    public record QualitySample(String department, String ticketId, int attempt, boolean passed,
                                double frustration) {
    }

    /**
     * The running quality score of one department: the accumulator of the reduce, itself an
     * entry in the ledger.
     *
     * @param department     the department
     * @param judged         drafts judged
     * @param passed         drafts that passed
     * @param frustrationSum the sum of frustration scores, for the mean
     */
    public record DepartmentQuality(String department, int judged, int passed, double frustrationSum) {
    }

    /**
     * A customer Jev scored as very angry: the cue that opens the council's vote.
     *
     * @param ticketId    the ticket
     * @param customer    the customer's name
     * @param message     what the customer wrote
     * @param frustration the score that triggered this
     */
    public record Escalation(String ticketId, String customer, String message, double frustration) {
    }

    /**
     * The council's decision, recorded when the third ballot closes the vote.
     *
     * @param ticketId the ticket
     * @param decision human or bot
     * @param tally    the ballots by option
     */
    public record EscalationDecision(String ticketId, String decision, String tally) {
    }

    /**
     * A ticket Jev routed to billing, with its approved reply; taken exactly once.
     *
     * @param ticketId the ticket
     * @param customer the customer's name
     * @param message  what the customer wrote
     * @param reply    the approved reply
     */
    public record BillingCase(String ticketId, String customer, String message, String reply) {
    }

    /**
     * The billing clerk's receipt: one per case, fleet-wide.
     *
     * @param ticketId    the ticket
     * @param action      what the clerk did
     * @param handledBy   the billing peer whose take the log committed
     * @param commitIndex the ordered log's commit index at the time
     */
    public record BillingReceipt(String ticketId, String action, String handledBy, long commitIndex) {
    }
}
