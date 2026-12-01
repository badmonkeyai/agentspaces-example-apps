package ai.badmonkey.agentspaces.superfriends.planner;

import ai.badmonkey.agentspaces.superfriends.wire.Inquiry;
import ai.badmonkey.agentspaces.superfriends.wire.Services;

import java.util.List;
import java.util.Set;

/**
 * The recall rule, by hand (CONTRACT.md section 7 item 1): ask every available gather service,
 * except a durable one whose knowledge is still fresh. Perishable services (the street: posts,
 * sentiment, buzz) are asked on every inquiry, so a repeat inquiry always has something to vote on.
 */
public final class RulePlanning implements Planning {

    @Override
    public List<Services.Spec> plan(Inquiry inquiry, List<Services.Spec> available, Set<String> fresh) {
        return available.stream()
                .filter(spec -> spec.perishable() || !fresh.contains(spec.name()))
                .toList();
    }
}
