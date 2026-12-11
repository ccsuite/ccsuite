package ccsuite.ccacc;

import module java.base;
import ccsuite.oauthswap.watch.*;

/**
 * Runs what each paid lane outside the normal folder needs while the account watcher is on: a {@link UsageWatcher} over only that lane's accounts (its own switcher, own
 * folder, own readings), and a {@link LaneKeeper} that keeps its login fresh. The lane in the normal folder is run by {@link Parts#watcher} as before. {@link #sync()} makes
 * the set of runners match the lanes now (a lane appears with its first account, goes with its last, and a lane moved to another folder is restarted).
 */
final class LaneRunner {

    record Running(OrgLane lane, WatchBridge bridge, UsageWatcher watcher) {}

    final Parts parts;
    final Map<String, Running> running = new ConcurrentHashMap<>();
    final ScheduledExecutorService keeper = Executors.newSingleThreadScheduledExecutor(r -> { var t = new Thread(r, "lane-keeper"); t.setDaemon(true); return t; });
    ScheduledFuture<?> keepTask;
    /** What the token keepers did lately, newest last (for `ccacc lanes org status`). */
    final Deque<String> log = new ConcurrentLinkedDeque<>();

    void log(String line) { log.add(java.time.LocalTime.now().withNano(0) + " " + line); while (log.size() > 30) log.pollFirst(); }
    WatchMode mode = WatchMode.AUTO;

    LaneRunner(Parts parts) { this.parts = parts; }

    synchronized void sync() {
        if (parts.core == null) return;
        var want = new HashMap<String, OrgLane>();
        for (var l : parts.core.lanes().lanes) if (parts.settings.decl(l.id()).map(OrgLaneDecl::enabled).orElse(true) && parts.core.laneCore(l) != null && !parts.core.laneCore(l).swap.eligible().isEmpty()) want.put(l.id(), l);
        running.keySet().stream().filter(id -> !want.containsKey(id) || !want.get(id).configDir().equals(running.get(id).lane.configDir())).toList().forEach(this::stop);
        var before = running.size();
        want.forEach((id, l) -> running.computeIfAbsent(id, k -> start(l)));
        if (running.size() > before) keeper.schedule(this::keepAll, 2, TimeUnit.SECONDS);   // a lane that just appeared is looked after at once, not at the next round
        if (keepTask == null) keepTask = keeper.scheduleWithFixedDelay(this::keepAll, 5, 600, TimeUnit.SECONDS);
    }

    Running start(OrgLane l) {
        var core = parts.core.laneCore(l);
        var cfg = WatchConfig.defaults();
        var bridge = new WatchBridge();
        var w = new UsageWatcher(core.usage, core.swap, new SwitchPlanner(cfg.depletedAtPct(), cfg.minTargetHeadroom()), BalancePlanner.of(cfg), cfg, bridge);
        w.mode(modeOf(l.id()));
        w.start();
        return new Running(l, bridge, w);
    }

    void stop(String id) { var r = running.remove(id); if (r != null) r.watcher.stop(); }

    void keepAll() {
        for (var r : running.values()) {
            var core = parts.core.laneCore(r.lane);
            if (core == null) continue;
            new LaneKeeper(core, parts.core.store, parts.core.oauth::refresh).pass().forEach(line -> { System.err.println("ccacc: " + line); log(r.lane.launcher() + ": " + line); });
        }
    }

    /** The lane's own mode when one was declared, else the global one. */
    WatchMode modeOf(String laneId) {
        var own = parts.settings.decl(laneId).map(OrgLaneDecl::mode).orElse("");
        return own.isBlank() ? mode : WatchMode.valueOf(own.toUpperCase(Locale.ROOT));
    }

    /** The global mode changed: every lane without a mode of its own follows. */
    void mode(WatchMode m) { mode = m; applyModes(); }

    /** Pushes each running lane's effective mode to its watcher (after the global mode or a lane's own mode changed). */
    void applyModes() { running.forEach((id, r) -> r.watcher.mode(modeOf(id))); }

    void pollNow() { running.values().forEach(r -> r.watcher.pollNow()); }

    synchronized void stopAll() {
        List.copyOf(running.keySet()).forEach(this::stop);
        if (keepTask != null) keepTask.cancel(false);
        keepTask = null;
    }
}
