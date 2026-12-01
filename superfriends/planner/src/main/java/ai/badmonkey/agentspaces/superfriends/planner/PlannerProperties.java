package ai.badmonkey.agentspaces.superfriends.planner;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

import java.time.Duration;

/**
 * The planner's own settings ({@code superfriends.*}).
 *
 * @param operator {@code console} makes the decision handler wait for a console {@code Approval};
 *                 anything else writes a simulated one (CONTRACT.md section 9)
 * @param model    the OpenAI model name for a live run, and the name the scripted model reports
 * @param desk     how long to wait for the three desk volunteers before giving up on the ordered log
 * @param chair    how long the chair waits for service cards before planning an inquiry
 */
@ConfigurationProperties("superfriends")
public record PlannerProperties(@DefaultValue("simulated") String operator,
                                @DefaultValue("gpt-4.1-mini") String model,
                                @DefaultValue Desk desk,
                                @DefaultValue Chair chair) {

    public static final String CONSOLE = "console";

    public record Desk(@DefaultValue("90s") Duration timeout) {
    }

    /**
     * @param cardWait    the longest the chair waits for any gather service card to be visible
     * @param cardSettle  how long the set of visible cards must stay unchanged before the chair plans
     * @param reportPhase whether the decision handler writes the report-phase requests (chart, report,
     *                    deck) to {@code tasks}; the Embabel seat sets it false and commissions the
     *                    dossier itself as a planned step
     */
    public record Chair(@DefaultValue("5s") Duration cardWait, @DefaultValue("1s") Duration cardSettle,
                        @DefaultValue("true") boolean reportPhase, @DefaultValue("20s") Duration fillWait) {
    }

    public boolean consoleOperator() {
        return CONSOLE.equalsIgnoreCase(operator);
    }
}
