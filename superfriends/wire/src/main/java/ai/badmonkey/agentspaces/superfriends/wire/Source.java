package ai.badmonkey.agentspaces.superfriends.wire;

/** Where a claim came from: a URL, a title, and the id of the space entry it was read from (either may be empty). */
public record Source(String url, String title, String entryId) {
    public static Source url(String url, String title) { return new Source(url, title, ""); }
    public static Source entry(String entryId, String title) { return new Source("", title, entryId); }
    /** A file in the content swarm, cited by its content root ({@link Hall#SWARM_SCHEME}{@code <root>}). */
    public static Source swarm(String root, String title) { return new Source(Hall.SWARM_SCHEME + root, title, ""); }
}
