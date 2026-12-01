package ai.badmonkey.agentspaces.superfriends.planner;

import ai.badmonkey.agentspaces.agent.AgentSpaces;
import ai.badmonkey.agentspaces.agent.annotation.SpaceNotify;
import ai.badmonkey.agentspaces.content.Content;
import ai.badmonkey.agentspaces.content.Fetch;
import ai.badmonkey.agentspaces.spring.SpaceAgent;
import ai.badmonkey.agentspaces.superfriends.common.Swarm;
import ai.badmonkey.agentspaces.superfriends.wire.Artifact;
import ai.badmonkey.agentspaces.superfriends.wire.Hall;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.Optional;

/**
 * The archive (CONTRACT.md section 12): the chair keeps a copy of every inquiry's files. Each
 * {@link Artifact} announced in {@code reports} starts a fetch from the swarm; the planner then
 * holds the file and serves it, so a dossier, deck or chart stays available when its author
 * leaves. The console's content panel shows the roots, their holders and the fetches.
 */
@SpaceAgent(name = "archive", description = "Keeps a copy of every inquiry's files from the content swarm",
        goals = {"keep the files"})
public class Archive {

    private static final Logger LOG = LoggerFactory.getLogger(Archive.class);

    private final AgentSpaces.GroupContext group;

    public Archive(AgentSpaces.GroupContext group) {
        this.group = group;
    }

    @SpaceNotify(space = Hall.REPORTS, description = "Fetches each announced file into the planner's store")
    public void keep(Artifact artifact) {
        Optional<Content> swarm = Swarm.of(group);
        if (swarm.isEmpty()) {
            return;
        }
        Fetch fetch = swarm.get().fetch(artifact.root());
        swarm.get().onFetchDone(artifact.root(), () -> {
            if (fetch.complete()) {
                LOG.info("archive: {} {} ({}, {} bytes) published by {}", artifact.inquiryId(), artifact.name(),
                        artifact.root(), artifact.size(), artifact.publisher());
            } else {
                LOG.warn("archive: {} {} did not arrive: {}", artifact.inquiryId(), artifact.name(),
                        fetch.failure().map(Throwable::getMessage).orElse("cancelled"));
            }
        });
    }
}
