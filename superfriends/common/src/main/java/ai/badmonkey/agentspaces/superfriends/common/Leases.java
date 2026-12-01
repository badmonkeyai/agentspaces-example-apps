package ai.badmonkey.agentspaces.superfriends.common;

import ai.badmonkey.agentspaces.api.space.Lease;

import java.time.Duration;

/**
 * The hall's write leases (CONTRACT.md section 4): knowledge 30 days, signals one hour, task
 * requests one hour, reports 30 days, orders one hour, inquiries one hour.
 */
public final class Leases {

    public static final Lease KNOWLEDGE = Lease.of(Duration.ofDays(30));
    public static final Lease SIGNALS = Lease.of(Duration.ofHours(1));
    public static final Lease TASKS = Lease.of(Duration.ofHours(1));
    public static final Lease REPORTS = Lease.of(Duration.ofDays(30));
    public static final Lease ORDERS = Lease.of(Duration.ofHours(1));
    public static final Lease INQUIRIES = Lease.of(Duration.ofHours(1));

    private Leases() {
    }
}
