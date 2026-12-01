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
package ai.badmonkey.agentspaces.opscenter.models;

import org.springframework.ai.chat.messages.AssistantMessage;
import org.springframework.ai.chat.model.ChatModel;
import org.springframework.ai.chat.model.ChatResponse;
import org.springframework.ai.chat.model.Generation;
import org.springframework.ai.chat.prompt.Prompt;

import java.time.Duration;
import java.util.List;
import java.util.Locale;

/**
 * A Spring AI {@link ChatModel} with a script instead of weights, so the demo and its
 * tests run with no API key and the same {@code ChatClient} code path as a live model:
 * the prompt still carries Spring AI's format instructions, and the answer still binds
 * through {@code .entity(Class)}. Each role answers in the JSON shape its agent expects.
 * A small think time keeps the pacing honest: the triage worker is killed while the
 * model "thinks".
 */
public final class ScriptedChatModel implements ChatModel {

    private final String role;
    private final Duration thinkTime;

    public ScriptedChatModel(String role, Duration thinkTime) {
        this.role = role;
        this.thinkTime = thinkTime;
    }

    @Override
    public ChatResponse call(Prompt prompt) {
        pause();
        String text = prompt.getContents().toLowerCase(Locale.ROOT);
        return new ChatResponse(List.of(new Generation(new AssistantMessage(answer(text)))));
    }

    private String answer(String text) {
        if (role.startsWith("judge")) {
            return judge(text);
        }
        return switch (role) {
            case "triage" -> triage(text);
            case "remediation" -> remediation(text);
            default -> "{}";
        };
    }

    private static String triage(String text) {
        if (text.contains("disk")) {
            return json("cause", "The data volume on db-primary is at 98 percent and the write-ahead log "
                    + "can no longer flush, so writes are stalling", "confidence", 0.86);
        }
        if (text.contains("latency")) {
            return json("cause", "The checkout API's connection pool is exhausted after the last deploy "
                    + "doubled its fan-out to the pricing service", "confidence", 0.78);
        }
        if (text.contains("error rate") || text.contains("auth-gateway")) {
            return json("cause", "The auth gateway's token-refresh path is failing because its upstream "
                    + "signing credential expired at midnight", "confidence", 0.74);
        }
        if (text.contains("payments-vault")) {
            return json("cause", "A payments service account key was committed to a public repository "
                    + "and may already be in use", "confidence", 0.81);
        }
        return json("cause", "No known signature matches the summary; a human should look", "confidence", 0.35);
    }

    private static String remediation(String text) {
        if (text.contains("db-primary") || text.contains("write-ahead")) {
            return "{\"action\":\"Fail over to the standby and rebuild the primary's data volume\","
                    + "\"rationale\":\"The standby is in sync and the primary cannot be grown in place\","
                    + "\"reversible\":false}";
        }
        if (text.contains("connection pool") || text.contains("checkout")) {
            return "{\"action\":\"Roll back checkout-api to the previous release\","
                    + "\"rationale\":\"The regression arrived with the deploy and the previous image is still warm\","
                    + "\"reversible\":true}";
        }
        if (text.contains("signing credential") || text.contains("token-refresh")) {
            return "{\"action\":\"Rotate the gateway's upstream signing credential and restart the token-refresh workers\","
                    + "\"rationale\":\"The expired credential is the only failing dependency and rotation is scripted\","
                    + "\"reversible\":true}";
        }
        if (text.contains("service account key")) {
            return "{\"action\":\"Revoke the exposed service credential and purge it from the repository history\","
                    + "\"rationale\":\"The key is public already, and a revoked key cannot be restored\","
                    + "\"reversible\":false}";
        }
        return "{\"action\":\"Open a ticket for an on-call engineer\","
                + "\"rationale\":\"The cause is unknown and no automated action is safe\",\"reversible\":true}";
    }

    private String judge(String text) {
        // Judge the proposal, not the judge's own brief: the concern line names its topics too.
        int at = text.indexOf("proposal:");
        String proposal = at >= 0 ? text.substring(at) : text;
        boolean irreversible = proposal.contains("reversible: no");
        return switch (role) {
            case "judge-change" -> irreversible
                    ? json("option", "reject", "reason",
                            "An irreversible change outside a maintenance window needs a named owner first")
                    : json("option", "approve", "reason", "Reversible, and the rollback path is known");
            case "judge-security" -> proposal.contains("credential")
                    ? json("option", "reject", "reason", "Touches credentials; needs a security review")
                    : json("option", "approve", "reason", "No change to the trust boundary");
            default -> json("option", "approve", "reason",
                    irreversible ? "Customer impact outweighs the rebuild cost" : "Low blast radius");
        };
    }

    private static String json(String k1, String v1, String k2, Object v2) {
        String second = v2 instanceof String s ? "\"" + s + "\"" : String.valueOf(v2);
        return "{\"" + k1 + "\":\"" + v1 + "\",\"" + k2 + "\":" + second + "}";
    }

    private void pause() {
        if (thinkTime.isZero()) {
            return;
        }
        try {
            Thread.sleep(thinkTime);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }
}
