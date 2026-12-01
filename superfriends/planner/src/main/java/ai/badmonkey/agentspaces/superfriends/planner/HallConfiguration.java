package ai.badmonkey.agentspaces.superfriends.planner;

import ai.badmonkey.agentspaces.agent.AgentSpaces;
import ai.badmonkey.agentspaces.agent.capability.VoteClient;
import ai.badmonkey.agentspaces.superfriends.common.Assets;
import ai.badmonkey.agentspaces.superfriends.wire.Hall;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * The hall as beans: the group context, the two-asset client, the vote client, and the planning
 * seam. The starter builds the {@link AgentSpaces} facade with every space registered before any
 * agent bean is created, so these resolve at construction time.
 */
@Configuration(proxyBeanMethods = false)
public class HallConfiguration {

    /** The planner's name on everything it writes. */
    public static final String PEER = "planner";

    /** The group; Spring must not close it (the starter's lifecycle does). */
    @Bean(destroyMethod = "")
    public AgentSpaces.GroupContext hallGroup(AgentSpaces spaces) {
        return spaces.group(Hall.GROUP);
    }

    @Bean
    public Assets hallAssets(AgentSpaces.GroupContext group) {
        return new Assets(group.space(Hall.DATA), group.discovery(), PEER);
    }

    /** The starter registers no client factory, so the vote client is built directly over the group. */
    @Bean
    public VoteClient hallVotes(AgentSpaces.GroupContext group) {
        return new VoteClient.Factory().create(group);
    }

    /** The hand-written planning rule; the Embabel profile replaces this bean with a GOAP planner. */
    @Bean
    @ConditionalOnMissingBean(Planning.class)
    public Planning planning() {
        return new RulePlanning();
    }
}
