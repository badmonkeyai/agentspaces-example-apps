package ai.badmonkey.agentspaces.superfriends.planner.embabel;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

import java.time.Duration;

/**
 * The Embabel seat's own settings ({@code superfriends.embabel.*}); only {@link EmbabelPlannerApp}
 * binds them.
 *
 * @param decisionTimeout how long {@code awaitDecision} waits for the analysts' decision
 * @param actionTimeout   how long a generated fleet action (the report round trip) waits for its result
 * @param cardWait        how long the seat waits for the report card and the generated agent before planning
 * @param maxAgeMinutes   the {@code maxAgeMinutes} on the inquiries the planner opens (the recall rule)
 */
@ConfigurationProperties("superfriends.embabel")
public record EmbabelProperties(@DefaultValue("5m") Duration decisionTimeout,
                                @DefaultValue("2m") Duration actionTimeout,
                                @DefaultValue("60s") Duration cardWait,
                                @DefaultValue("360") int maxAgeMinutes) {
}
