package ai.badmonkey.agentspaces.superfriends.wire;

/** A reference to an entity by kind and name: {@code (company, ACME Robotics)}, {@code (person, Dana Vale)}. */
public record Ref(String kind, String name) {
    public static Ref company(String name) { return new Ref("company", name); }
    public static Ref person(String name) { return new Ref("person", name); }
    public static Ref place(String name) { return new Ref("place", name); }
    public static Ref ticker(String symbol) { return new Ref("ticker", symbol); }
    public static Ref thing(String name) { return new Ref("thing", name); }
}
