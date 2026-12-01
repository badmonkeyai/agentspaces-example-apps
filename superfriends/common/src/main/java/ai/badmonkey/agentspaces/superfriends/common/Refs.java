package ai.badmonkey.agentspaces.superfriends.common;

import ai.badmonkey.agentspaces.superfriends.wire.Ref;

/** The {@code kind:name} form of the fixtures' relation rows, as a {@link Ref}. */
public final class Refs {

    private Refs() {
    }

    /** {@code company:ACME Robotics} to a {@link Ref}; a bare name is a thing. */
    public static Ref parse(String kindColonName) {
        int colon = kindColonName.indexOf(':');
        if (colon < 0) {
            return Ref.thing(kindColonName.trim());
        }
        return new Ref(kindColonName.substring(0, colon).trim(), kindColonName.substring(colon + 1).trim());
    }
}
