package ai.badmonkey.agentspaces.superfriends.planner.embabel;

import ai.badmonkey.agentspaces.agent.AgentSpaces;
import ai.badmonkey.agentspaces.agent.remote.RemoteAction;
import ai.badmonkey.agentspaces.agent.remote.RemoteActions;
import ai.badmonkey.agentspaces.api.space.Lease;
import ai.badmonkey.agentspaces.common.id.PeerId;
import ai.badmonkey.agentspaces.embabel.EmbabelRemoteActions;
import ai.badmonkey.agentspaces.superfriends.wire.Chart;
import ai.badmonkey.agentspaces.superfriends.wire.Deck;
import ai.badmonkey.agentspaces.superfriends.wire.Dossier;
import ai.badmonkey.agentspaces.superfriends.wire.Hall;
import ai.badmonkey.agentspaces.superfriends.wire.ReportRequest;
import ai.badmonkey.agentspaces.superfriends.wire.ServiceDone;
import ai.badmonkey.agentspaces.superfriends.wire.Services;
import com.embabel.agent.core.Action;
import com.embabel.agent.core.Agent;
import com.embabel.agent.core.AgentPlatform;

import java.time.Duration;
import java.util.List;
import java.util.Optional;

/**
 * The planner's view of the hall as Embabel actions. {@link RemoteActions#over} alone would route a
 * request by the card's declared take space ({@code tasks}) but await the result in that same space;
 * the hall's services take from {@code tasks} and complete into {@code knowledge} (gather,
 * {@link ServiceDone}) or {@code reports} (report phase: {@link Dossier}, {@link Chart}, {@link Deck}),
 * so the routes are spelled out here, as opscenter's {@code Bridge} does. The starter's
 * auto-configuration backs off to this bean and its auto-deployer deploys it.
 */
public final class HallBridge {

    /** The generated fleet agent's name on the platform; the starter's default, kept so logs read alike. */
    public static final String AGENT_NAME = "remoteFleet";
    public static final String AGENT_DESCRIPTION =
            "The superfriends hall's services, one typed action per live card: gather services into "
                    + "knowledge, report-phase services into reports";
    /** The generated action for Claude's report service: {@code <agent>_<InputType>}. */
    public static final String REPORT_ACTION = "report_ReportRequest";

    private HallBridge() {
    }

    public static RemoteActions remoteActions(AgentSpaces.GroupContext group, PeerId self) {
        RemoteActions remote = RemoteActions.over(group, self).writeLease(Lease.of(Duration.ofHours(1)));
        for (Services.Spec spec : Services.ALL) {
            remote.route(spec.requestType(), Hall.TASKS);
        }
        return remote.resultsIn(ServiceDone.class, Hall.KNOWLEDGE)
                .resultsIn(Dossier.class, Hall.REPORTS)
                .resultsIn(Chart.class, Hall.REPORTS)
                .resultsIn(Deck.class, Hall.REPORTS);
    }

    public static EmbabelRemoteActions bridge(RemoteActions remote, Duration actionTimeout) {
        return new EmbabelRemoteActions(remote, actionTimeout, AGENT_NAME, AGENT_DESCRIPTION);
    }

    /** The report action, once its card has arrived: a {@link ReportRequest} in, a {@link Dossier} out. */
    public static Optional<RemoteAction> reportAction(RemoteActions remote) {
        return remote.consuming(ReportRequest.class).stream()
                .filter(a -> Dossier.class.equals(a.outputType())).findFirst();
    }

    /** Whether the platform's generated fleet agent currently carries the report action. */
    public static boolean reportDeployed(AgentPlatform platform) {
        return fleetAgent(platform).map(agent -> agent.getActions().stream()
                .anyMatch(a -> a.getName().contains(REPORT_ACTION))).orElse(false);
    }

    public static Optional<Agent> fleetAgent(AgentPlatform platform) {
        return platform.agents().stream().filter(a -> AGENT_NAME.equals(a.getName())).findFirst();
    }

    /** The names of every action the platform knows right now (local agents and the fleet's). */
    public static List<String> actionNames(AgentPlatform platform) {
        return platform.agents().stream().flatMap(a -> a.getActions().stream()).map(Action::getName).sorted().toList();
    }

    /**
     * Waits for the report card to be discovered and its generated action to be deployed, so the plan
     * is made over a fleet that can carry it out.
     */
    public static boolean awaitReport(RemoteActions remote, AgentPlatform platform, Duration timeout)
            throws InterruptedException {
        long deadline = System.nanoTime() + timeout.toNanos();
        while (System.nanoTime() < deadline) {
            if (reportAction(remote).isPresent() && reportDeployed(platform)) {
                return true;
            }
            Thread.sleep(200);
        }
        return reportAction(remote).isPresent() && reportDeployed(platform);
    }
}
