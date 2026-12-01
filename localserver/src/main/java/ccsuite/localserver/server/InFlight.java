package ccsuite.localserver.server;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * Calls in flight per account, for the whole process (the paid lane and the gate share it), and the order that spreads a burst.
 *
 * <p>Measured 2026-12-02 on a team seat and on a Max 20x seat, through this proxy and direct to Anthropic alike: one account
 * answers about 2 calls a second. Beyond about 5 in flight the extra calls wait in Anthropic's queue (20 at once: all answered,
 * about 10 s each), and at about 100 in flight most connections are reset. The weekly-pace ranking alone sent every concurrent
 * call to the same top account, so a burst used one account's 2 calls a second however many accounts were registered.
 *
 * <p>{@link #spread} keeps the ranking while an account has fewer than {@link #SOFT_CAP} calls in flight, so ordinary traffic
 * stays on the best-paced account (and on its prompt cache), and moves a burst on to the next accounts only once that one is
 * full. When every account is full, the least loaded goes first.
 */
public final class InFlight {
    /** Calls in flight on one account before the next account is preferred ({@code -Dccsuite.inflight.perAccount=N}). */
    public static final int SOFT_CAP = Integer.getInteger("ccsuite.inflight.perAccount", 5);

    static final ConcurrentHashMap<String, AtomicInteger> N = new ConcurrentHashMap<>();

    private InFlight() {}

    public static int of(String id) { var n = N.get(id); return n == null ? 0 : n.get(); }

    public static void begin(String id) { N.computeIfAbsent(id, k -> new AtomicInteger()).incrementAndGet(); }

    public static void end(String id) { var n = N.get(id); if (n != null) n.decrementAndGet(); }

    /** The ranked accounts, those with room under the cap first in their ranked order, then the full ones, fewest in flight first. */
    public static List<String> spread(List<String> ranked) {
        if (ranked.size() < 2) return ranked;
        var room = new ArrayList<String>();
        var full = new ArrayList<String>();
        for (var id : ranked) (of(id) < SOFT_CAP ? room : full).add(id);
        if (full.isEmpty()) return ranked;
        full.sort(Comparator.comparingInt(InFlight::of));   // stable: ties keep their ranked order
        room.addAll(full);
        return room;
    }
}
