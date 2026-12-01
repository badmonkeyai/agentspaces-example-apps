package ai.badmonkey.agentspaces.superfriends.planner;

import ai.badmonkey.agentspaces.agent.AgentSpaces;
import ai.badmonkey.agentspaces.agent.annotation.SpaceNotify;
import ai.badmonkey.agentspaces.agent.annotation.SpaceRef;
import ai.badmonkey.agentspaces.api.space.Lease;
import ai.badmonkey.agentspaces.api.space.Space;
import ai.badmonkey.agentspaces.discovery.DiscoveryService;
import ai.badmonkey.agentspaces.spring.SpaceAgent;
import ai.badmonkey.agentspaces.superfriends.common.Assets;
import ai.badmonkey.agentspaces.superfriends.common.Cards;
import ai.badmonkey.agentspaces.superfriends.common.Recall;
import ai.badmonkey.agentspaces.superfriends.common.Tags;
import ai.badmonkey.agentspaces.superfriends.wire.EvidenceExpected;
import ai.badmonkey.agentspaces.superfriends.wire.Hall;
import ai.badmonkey.agentspaces.superfriends.wire.Inquiry;
import ai.badmonkey.agentspaces.superfriends.wire.InquiryClosed;
import ai.badmonkey.agentspaces.superfriends.wire.Services;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Objects;
import java.util.Set;

/**
 * The chair's first move (CONTRACT.md section 7 item 1). On every {@link Inquiry}: list the gather
 * services with a live card, ask the graph which are fresh, let the {@link Planning} seam choose,
 * write one request per chosen service to {@code tasks} and an {@link EvidenceExpected} to
 * {@code knowledge} for the join to count against. With no service available the inquiry is
 * abandoned in {@code reports}.
 */
@SpaceAgent(name = "chair", description = "Turns an inquiry into service requests the fleet's services take",
        goals = {"plan inquiries"})
public class Chair {

    private static final Logger LOG = LoggerFactory.getLogger(Chair.class);
    static final String SERVICE = "chair";
    static final Lease KNOWLEDGE_LEASE = Lease.of(Duration.ofDays(30));
    static final Lease TASK_LEASE = Lease.of(Duration.ofHours(1));
    static final Lease REPORT_LEASE = Lease.of(Duration.ofDays(30));

    @SpaceRef(Hall.TASKS)
    Space tasks;
    @SpaceRef(Hall.KNOWLEDGE)
    Space knowledge;
    @SpaceRef(Hall.REPORTS)
    Space reports;

    private final DiscoveryService discovery;
    private final Assets assets;
    private final Planning planning;
    private final PlannerProperties.Chair settings;

    public Chair(AgentSpaces.GroupContext group, Assets assets, Planning planning, PlannerProperties properties) {
        this.discovery = Objects.requireNonNull(group, "group").discovery();
        this.assets = Objects.requireNonNull(assets, "assets");
        this.planning = Objects.requireNonNull(planning, "planning");
        this.settings = Objects.requireNonNull(properties, "properties").chair();
    }

    @SpaceNotify(space = Hall.INQUIRIES, description = "Plans the gather phase of an inquiry")
    public void open(Inquiry inquiry) {
        String id = inquiry.inquiryId();
        String ticker = inquiry.ticker();
        List<Services.Spec> available = awaitCards();
        Set<String> fresh = inquiry.maxAgeMinutes() > 0
                ? Recall.freshServices(assets, ticker, Duration.ofMinutes(inquiry.maxAgeMinutes()), Instant.now())
                : Set.of();
        List<Services.Spec> chosen = planning.plan(inquiry, available, fresh);
        if (chosen.isEmpty()) {
            String why = available.isEmpty() ? "no gather service has a live card"
                    : "every available service (" + names(available) + ") is fresh within "
                    + inquiry.maxAgeMinutes() + " minutes";
            LOG.warn("inquiry {} on {} abandoned: {}", id, ticker, why);
            reports.write(new InquiryClosed(id, ticker, "abandoned", why, Instant.now()), REPORT_LEASE,
                    Tags.of(id, ticker, SERVICE));
            return;
        }
        List<String> serviceNames = names(chosen);
        // Cards carry a 15-minute TTL and are not revoked on close, so a stopped peer's service can
        // linger in "available" for a while; the chosen list is logged so a reader can tell.
        LOG.info("inquiry {} on {}: asking {} (available {}, fresh {})", id, ticker, serviceNames, names(available), fresh);
        // The expectation first, so the join can count the ServiceDones however fast they land.
        knowledge.write(new EvidenceExpected(id, ticker, chosen.size(), serviceNames), KNOWLEDGE_LEASE,
                Tags.of(id, ticker, SERVICE));
        for (Services.Spec spec : chosen) {
            tasks.write(spec.request(id, ticker), TASK_LEASE, Tags.of(id, ticker, spec.name()));
        }
    }

    /** The gather services whose request type some live card consumes. */
    List<Services.Spec> available() {
        return Services.gather().stream().filter(spec -> hasCard(spec.requestType())).toList();
    }

    /** A live card consumes the request type; {@link Cards} accepts the schema name's {@code #vN} suffix. */
    boolean hasCard(Class<?> requestType) {
        return Cards.anyConsumer(discovery, requestType);
    }

    /**
     * Waits (bounded by {@code card-wait}) until at least one gather card is visible and the set of
     * visible cards has not changed for {@code card-settle}, so a fleet still gossiping its cards is
     * not planned against half a cast.
     */
    private List<Services.Spec> awaitCards() {
        long deadline = System.nanoTime() + settings.cardWait().toNanos();
        List<Services.Spec> seen = available();
        while (System.nanoTime() < deadline) {
            if (!seen.isEmpty()) {
                sleep(settings.cardSettle());
                List<Services.Spec> again = available();
                if (again.equals(seen)) {
                    return again;
                }
                seen = again;
                continue;
            }
            sleep(Duration.ofMillis(100));
            seen = available();
        }
        return seen;
    }

    private static void sleep(Duration d) {
        try {
            Thread.sleep(Math.max(1, d.toMillis()));
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }

    private static List<String> names(List<Services.Spec> specs) {
        return specs.stream().map(Services.Spec::name).toList();
    }
}
