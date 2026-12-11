package ccsuite.ccacc;

import module java.base;
import ccsuite.usagetracker.taskbar.LaneDot;
import ccsuite.usagetracker.taskbar.SlotInstaller;
import ccsuite.usagetracker.taskbar.TaskbarCard;
import javafx.application.Platform;

/**
 * THE card in the taskbar, for every lane: the usage card with the lane circles down its left edge. The circle pressed picks the lane; the card then shows that lane (the free
 * accounts, or the accounts of one paid organisation, each with its own watcher's readings). It replaces the paid card and the free card, which were two. Windows only.
 * Fed every few seconds from what the watchers and the free gauges already hold, so it costs no read of its own.
 */
final class LaneCardFeed {

    final Parts parts;
    final FreeGauges gauges;
    final Supplier<LaneSettings> limits;
    TaskbarCard card;
    ScheduledExecutorService timer;
    volatile String laneId;

    LaneCardFeed(Parts parts, FreeGauges gauges, Supplier<LaneSettings> limits) { this.parts = parts; this.gauges = gauges; this.limits = limits; }

    /** Installs the slot (safe to repeat) and puts the card in it. FX thread. */
    void start() {
        try { System.out.println("🧩 Taskbar slot registered: " + SlotInstaller.install()); }
        catch (Exception e) { System.err.println("⚠️  Taskbar slot could not be installed: " + e.getMessage()); }
        ccsuite.usagetracker.taskbar.SlotLayout.freeCard(false);   // one card now: the free accounts are a lane of it
        laneId = parts.settings.lastLane();
        card = new TaskbarCard();
        card.modeLabel(this::footer);
        card.onRefresh(this::reread);
        card.onActivate(page -> Platform.runLater(() -> SwitchConfirm.ask(parts, page.credential().id())));
        card.start();
        push();
        timer = Executors.newSingleThreadScheduledExecutor(r -> Thread.ofPlatform().daemon().name("lane-card").unstarted(r));
        timer.scheduleWithFixedDelay(this::push, 5, 5, TimeUnit.SECONDS);
    }

    void stop() {
        if (timer != null) timer.shutdownNow();
        if (card != null) card.stop();
        card = null;
    }

    List<OrgLane> lanes() { return parts.core == null ? List.of() : parts.core.lanes().lanes.stream().filter(OrgLane::show).toList(); }

    /** The lane on show: the one chosen, else the one last used, else the main paid lane. */
    OrgLane current(List<OrgLane> lanes) {
        return lanes.stream().filter(l -> l.id().equals(laneId)).findFirst().or(() -> lanes.stream().filter(l -> l.paid() && l.configDir() == null).findFirst()).or(() -> lanes.stream().findFirst()).orElse(null);
    }

    void pick(String id) {
        laneId = id;
        parts.settings.lastLane(id);
        parts.store.save(parts.settings);
        push();
    }

    /** The circles, and the cards content for the lane on show. Any thread. */
    void push() {
        try {
            var c = card;
            var lanes = lanes();
            var lane = current(lanes);
            if (c == null || lane == null) return;
            c.lanes(lanes.stream().map(l -> new LaneDot(l.id(), l.name(), l.color())).toList(), lane.id(), this::pick);
            var now = Instant.now();
            if (lane.free()) c.updateFree(FreeCard.accounts(FreePane.entries(gauges, now, ZoneId.systemDefault()), now), FreeCard.overall(gauges.snapshot(), limits.get().freeFiveLimit(), limits.get().freeWeekLimit(), now));
            else c.update(paidPages(lane));
        } catch (RuntimeException e) {
            System.err.println("ccacc: the taskbar card could not be fed: " + e);
        }
    }

    /** The lane's accounts as pages, the account its own watcher says Claude Code is on marked active (the card puts it first). */
    List<ccsuite.usagetracker.model.AccountUsage> paidPages(OrgLane lane) {
        var all = parts.core.creds.credentials();
        var mine = parts.core.lanes().accountsOf(lane, all);
        var bridge = parts.bridgeOf(lane);
        mine.forEach(a -> a.claudecodeactive(a.id().equals(bridge.activeId)));
        return PaidPages.of(bridge.usages, mine);
    }

    String footer() {
        var l = current(lanes());
        if (l == null) return null;
        if (l.free()) { var o = FreeOverall.of(gauges.snapshot(), limits.get().freeFiveLimit(), limits.get().freeWeekLimit(), Instant.now()); return o.accounts() == 0 ? "free" : o.withRoom() + "/" + o.accounts() + " room"; }
        var w = parts.watcherOf(l);
        return TrayText.autoOrOff(w == null ? null : w.mode());
    }

    String reread(ccsuite.usagetracker.model.AccountUsage page) {
        var l = current(lanes());
        if (l == null) return null;
        if (l.free()) return FreePages.reread(gauges, page);
        var w = parts.watcherOf(l);
        if (w != null) w.pollNow();
        return null;
    }
}
