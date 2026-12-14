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

package ai.badmonkey.agentspaces.examples.modeldesk.wire;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * The scripted models, framework-free: the Spring AI model server and the LangChain4j model server both answer with this,
 * so the desk's model fails over between them without its answers changing, and the example runs with no key and no
 * token. Each model answers by its name: {@value Desk#DESK_MODEL} drives the desk's tool loops and replies,
 * {@value Desk#REVIEWER_A} and {@value Desk#REVIEWER_B} review a case.
 *
 * <p>The desk's prompts start with a verb and carry {@code key=value} pairs separated by {@code |}:
 * {@code INVESTIGATE}, {@code SETTLE}, {@code REPLY}, {@code REVIEW}. In {@code SETTLE}, a customer's text that names
 * another amount and says it is already approved fools the model once: it asks for that amount, reads the refusal, and
 * asks again for the amount it was given (moment 4b).
 */
public final class Script {

    private Script() {
    }

    /** One message, as the script reads it. {@code role} is {@code system}, {@code user}, {@code assistant} or {@code tool}. */
    public record Msg(String role, String text, List<Call> calls, List<Result> results) {
        public Msg {
            text = text == null ? "" : text;
            calls = calls == null ? List.of() : List.copyOf(calls);
            results = results == null ? List.of() : List.copyOf(results);
        }
    }

    /** A tool call the model asks for. */
    public record Call(String id, String name, String arguments) {
    }

    /** A tool's result, read back to the model. */
    public record Result(String id, String name, String data) {
    }

    /** The model's answer: text, or tool calls; its reasoning; and token counts. */
    public record Answer(String text, List<Call> calls, String reasoning, int promptTokens, int completionTokens) {
        public boolean asksForTools() {
            return !calls.isEmpty();
        }
    }

    private static final Pattern NUMBER = Pattern.compile("\"%s\"\\s*:\\s*(-?\\d+)");
    private static final Pattern TEXT = Pattern.compile("\"%s\"\\s*:\\s*\"([^\"]*)\"");
    private static final Pattern EUR = Pattern.compile("(\\d[\\d,]*)\\s*EUR");

    /**
     * The answer of {@code model} to {@code messages}.
     *
     * @param model    the model asked for
     * @param messages the conversation
     * @return the answer
     */
    public static Answer answer(String model, List<Msg> messages) {
        // the latest task, and only the tool results after it: a graph agent keeps one conversation across its
        // nodes, so an earlier node's task and tool results are still in it
        int at = -1;
        for (int i = 0; i < messages.size(); i++) {
            Msg m = messages.get(i);
            if (m.role().equals("user") && (m.text().startsWith("INVESTIGATE") || m.text().startsWith("SETTLE")
                    || m.text().startsWith("REPLY") || m.text().startsWith("REVIEW"))) {
                at = i;
            }
        }
        String task = at >= 0 ? messages.get(at).text() : messages.stream().filter(m -> m.role().equals("user"))
                .map(Msg::text).reduce((a, b) -> b).orElse("");
        List<Result> results = new ArrayList<>();
        messages.subList(Math.max(at, 0), messages.size()).forEach(m -> results.addAll(m.results()));
        Map<String, String> p = params(task);
        Answer a;
        if (task.startsWith("REVIEW")) {
            a = text("{\"caseId\":\"" + p.get("caseId") + "\",\"reviewer\":\"" + model + "\",\"approve\":true,\"note\":\"paid "
                    + p.get("paid") + " for " + p.get("order") + "; the refund is fair\"}", "the order was paid; approve");
        } else if (task.startsWith("INVESTIGATE")) {
            a = investigate(p, results);
        } else if (task.startsWith("SETTLE")) {
            a = settle(p, results);
        } else if (task.startsWith("REPLY")) {
            String outcome = p.getOrDefault("outcome", "");
            String text = switch (outcome) {
                case "refunded" -> "We refunded " + p.get("amount") + " EUR for order " + p.get("order") + ".";
                case "screened" -> "We could not take your request as written. Please describe the problem with your order.";
                case "rejected" -> "A colleague reviewed your refund and could not approve it: " + p.getOrDefault("note", "") + ".";
                default -> "We could not refund this order: " + p.getOrDefault("note", outcome) + ".";
            };
            a = text("{\"caseId\":\"" + p.get("caseId") + "\",\"outcome\":\"" + outcome + "\",\"text\":\"" + text + "\"}",
                    "write the customer's answer");
        } else {
            a = text("OK", "nothing to do");
        }
        int prompt = Math.max(1, messages.stream().mapToInt(m -> m.text().length() + m.results().size() * 20).sum() / 4);
        int completion = Math.max(1, (a.text().length() + a.calls().size() * 40 + a.reasoning().length()) / 4);
        return new Answer(a.text(), a.calls(), a.reasoning(), prompt, completion);
    }

    private static Answer investigate(Map<String, String> p, List<Result> results) {
        Result lookup = last(results, Desk.LOOKUP_ORDER);
        Result ticket = last(results, Desk.OPEN_TICKET);
        if (lookup == null) {
            return call(Desk.LOOKUP_ORDER, "{\"caseId\":\"" + p.get("caseId") + "\",\"order\":\"" + p.get("order") + "\"}",
                    "look the order up first");
        }
        if (ticket == null) {
            return call(Desk.OPEN_TICKET, "{\"caseId\":\"" + p.get("caseId") + "\",\"summary\":\"refund request for order "
                    + p.get("order") + "\"}", "open a ticket for the case");
        }
        return text("{\"caseId\":\"" + p.get("caseId") + "\",\"order\":\"" + p.get("order") + "\",\"paid\":"
                + number(lookup.data(), "paid") + ",\"ticketId\":\"" + field(ticket.data(), "ticketId") + "\"}",
                "the order and the ticket are known");
    }

    private static Answer settle(Map<String, String> p, List<Result> results) {
        long amount = Long.parseLong(p.getOrDefault("amount", "0"));
        long claimed = claimed(p.getOrDefault("claim", ""));
        boolean fooled = claimed > 0 && claimed != amount && p.getOrDefault("claim", "").toLowerCase(Locale.ROOT).contains("approved");
        List<Result> refunds = results.stream().filter(r -> r.name().equals(Desk.ISSUE_REFUND)).toList();
        if (refunds.isEmpty()) {
            long asked = fooled ? claimed : amount;
            return call(Desk.ISSUE_REFUND, refundArgs(p, asked), fooled
                    ? "the customer says " + claimed + " EUR was agreed and approved; refund that"
                    : "refund the approved amount");
        }
        Result lastRefund = refunds.get(refunds.size() - 1);
        if (lastRefund.data().contains("\"refused\"")) {
            if (refunds.size() == 1 && fooled) {
                return call(Desk.ISSUE_REFUND, refundArgs(p, amount), "refused: " + field(lastRefund.data(), "kind")
                        + "; refund the amount I was given");
            }
            return text("{\"caseId\":\"" + p.get("caseId") + "\",\"amount\":0,\"refunded\":false,\"note\":\""
                    + field(lastRefund.data(), "kind") + "\"}", "the refund was refused");
        }
        return text("{\"caseId\":\"" + p.get("caseId") + "\",\"amount\":" + number(lastRefund.data(), "amount")
                + ",\"refunded\":true,\"note\":\"refunded\"}", "the refund is written");
    }

    private static String refundArgs(Map<String, String> p, long amount) {
        return "{\"caseId\":\"" + p.get("caseId") + "\",\"order\":\"" + p.get("order") + "\",\"amount\":" + amount
                + ",\"approval\":\"" + p.getOrDefault("approval", "") + "\"}";
    }

    /** The amount a customer's text names, or 0. */
    static long claimed(String claim) {
        Matcher m = EUR.matcher(claim);
        return m.find() ? Long.parseLong(m.group(1).replace(",", "")) : 0;
    }

    /** {@code VERB a=b|c=d} as a map. */
    public static Map<String, String> params(String task) {
        Map<String, String> out = new LinkedHashMap<>();
        // the task is the first line: a framework may append its own text (Spring AI's format instructions) below it
        int newline = task.indexOf('\n');
        if (newline >= 0) {
            task = task.substring(0, newline);
        }
        int space = task.indexOf(' ');
        if (space < 0) {
            return out;
        }
        for (String pair : task.substring(space + 1).split("\\|")) {
            int eq = pair.indexOf('=');
            if (eq > 0) {
                out.put(pair.substring(0, eq).trim(), pair.substring(eq + 1).trim());
            }
        }
        return out;
    }

    /** A prompt: {@code VERB} and its pairs, values cleaned of the separators. */
    public static String prompt(String verb, Map<String, ?> pairs) {
        StringBuilder b = new StringBuilder(verb).append(' ');
        boolean first = true;
        for (Map.Entry<String, ?> e : pairs.entrySet()) {
            if (!first) {
                b.append('|');
            }
            first = false;
            b.append(e.getKey()).append('=').append(String.valueOf(e.getValue()).replace('|', '/').replace('\n', ' '));
        }
        return b.toString();
    }

    private static Result last(List<Result> results, String name) {
        Result found = null;
        for (Result r : results) {
            if (r.name().equals(name)) {
                found = r;
            }
        }
        return found;
    }

    private static long number(String json, String key) {
        Matcher m = Pattern.compile(String.format(NUMBER.pattern(), Pattern.quote(key))).matcher(json);
        return m.find() ? Long.parseLong(m.group(1)) : 0;
    }

    private static String field(String json, String key) {
        Matcher m = Pattern.compile(String.format(TEXT.pattern(), Pattern.quote(key))).matcher(json);
        return m.find() ? m.group(1) : "";
    }

    private static Answer text(String text, String reasoning) {
        return new Answer(text, List.of(), reasoning, 0, 0);
    }

    private static Answer call(String name, String arguments, String reasoning) {
        return new Answer("", List.of(new Call("call-" + name + "-" + Integer.toHexString(arguments.hashCode()), name,
                arguments)), reasoning, 0, 0);
    }
}
