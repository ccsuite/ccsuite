package ccsuite.ccacc;

import ccsuite.localserver.config.SettingsManager;
import ccsuite.ccgate.GateService;
import ccsuite.localserver.server.LocalServerService;
import ccsuite.oauthswap.watch.*;
import ccsuite.usagetracker.ui.UsageWidget;
import javafx.stage.Stage;

import java.io.IOException;

/**
 * The three parts of the app and their switches: the account watcher (cswap), the usage widget with its
 * taskbar card (ccu) and the local proxy (ccls). A part is on or off; what is on is remembered in the
 * settings. Everything here runs on the JavaFX thread except the watcher's own.
 */
final class Parts {

    final Core core;
    final CcaccSettingsStore store;
    final CcaccSettings settings;
    final WatchBridge bridge;
    final LocalServerService server;
    final GateService gate;
    UsageWatcher watcher;
    /** The watchers and token keepers of the paid lanes outside the normal folder. */
    final LaneRunner laneRunner = new LaneRunner(this);
    UsageWidget widget;
    ccsuite.ccrelay.RelayAgent relay;
    /** The ports with modes over the paid and the free lane; set by the app once the gauges exist, null in tests. */
    LaneHost lanes;
    String serverProblem, gateProblem, relayProblem;

    Parts(Core core, CcaccSettingsStore store, CcaccSettings settings, WatchBridge bridge, LocalServerService server, GateService gate) {
        this.core = core; this.store = store; this.settings = settings; this.bridge = bridge; this.server = server; this.gate = gate;
        bridge.activeChanged = id -> { var w = widget; if (w != null) w.activeChanged(id); };
    }

    // ---- watcher

    void startWatch() {
        if (watcher != null) return;
        var cfg = WatchConfig.defaults();
        watcher = new UsageWatcher(core.usage, core.swap, new SwitchPlanner(cfg.depletedAtPct(), cfg.minTargetHeadroom()),
                BalancePlanner.of(cfg), cfg, bridge);
        watcher.mode(settings.watchMode());
        watcher.start();
        laneRunner.mode(settings.watchMode());
        laneRunner.sync();
    }

    void stopWatch() {
        laneRunner.stopAll();
        if (watcher == null) return;
        watcher.stop();
        watcher = null;
    }

    void watch(boolean on) {
        settings.watch(on);
        store.save(settings);
        if (on) startWatch(); else stopWatch();
    }

    void mode(WatchMode m) {
        settings.watchMode(m);
        store.save(settings);
        if (watcher != null) watcher.mode(m);
        laneRunner.mode(m);
    }


    // ---- lanes: the watcher and the bridge (last poll, active account) of each paid lane

    static final WatchBridge NO_BRIDGE = new WatchBridge();

    /** The lane an account belongs to, or null when the account is not known. */
    OrgLane laneOfAccount(String id) {
        if (core == null || id == null) return null;
        var all = core.creds.credentials();
        return all.stream().filter(c -> id.equals(c.id())).findFirst().map(c -> core.lanes().laneOf(c)).orElse(null);
    }

    /** The watcher of a lane: the main {@link #watcher} for the lane in the normal folder, the lane runner's for the others, null when it is not running. */
    UsageWatcher watcherOf(OrgLane l) {
        if (l == null || l.free()) return null;
        if (l.configDir() == null) return watcher;
        var r = laneRunner.running.get(l.id());
        return r == null ? null : r.watcher();
    }

    /** The bridge of a lane (its last poll, active account and pending recommendation); an empty one when the lane has none running. */
    WatchBridge bridgeOf(OrgLane l) {
        if (l == null || l.free()) return NO_BRIDGE;
        if (l.configDir() == null) return bridge;
        var r = laneRunner.running.get(l.id());
        return r == null ? NO_BRIDGE : r.bridge();
    }

    /** The switcher of the folder an account lives in: its lane's, else the normal folder's. */
    ccsuite.oauthswap.SwapService swapFor(String accountId) {
        var l = laneOfAccount(accountId);
        var lc = l == null ? null : core.laneCore(l);
        return lc != null ? lc.swap : core.swap;
    }

    /** For `ccacc lanes org status`: each lane, whether its watcher runs, its accounts with their last reading, and what the token keepers did lately. */
    java.util.List<String> laneStatusLines() {
        var out = new java.util.ArrayList<String>();
        if (core == null) return out;
        var lanes = core.lanes();
        var all = core.creds.credentials();
        for (var l : lanes.lanes) {
            var on = settings.decl(l.id()).map(OrgLaneDecl::enabled).orElse(true);
            var w = watcherOf(l);
            out.add("%-9s %-10s %s%s".formatted(l.launcher(), l.name(), l.free() ? "free lane (see ccacc free)" : !on ? "switched off" : w == null ? "no watcher running" : "watcher " + w.mode().name().toLowerCase(), l.show() ? "" : "  (hidden)"));
            if (l.free()) continue;
            var b = bridgeOf(l);
            for (var c : lanes.accountsOf(l, all)) {
                var u = b.usages.get(c.id());
                out.add("    %-6s %s%s".formatted(c.id(), u == null ? "no reading yet" : "5h " + TrayText.fiveHour(u) + "  week " + TrayText.week(u), c.id().equals(b.activeId) ? "   <- Claude Code is on it" : ""));
            }
        }
        if (!laneRunner.log.isEmpty()) { out.add("token keepers:"); laneRunner.log.forEach(s -> out.add("    " + s)); }
        return out;
    }

    boolean usageOnTop() { return settings.usageWindowOnTop(); }

    /** Keeps the floating usage window above other windows, or not; applies at once and is saved. */
    void usageOnTop(boolean on) {
        settings.usageWindowOnTop(on);
        store.save(settings);
        if (laneWidget != null) laneWidget.window.onTop(on);
    }

    UsageWatcher watcherFor(String accountId) { var l = laneOfAccount(accountId); return l == null ? watcher : watcherOf(l); }

    WatchBridge bridgeFor(String accountId) { var l = laneOfAccount(accountId); return l == null ? bridge : bridgeOf(l); }

    // ---- widget and taskbar card

    /** Who Claude Code is logged into right now; the widget puts that account first whatever the file says. */
    String liveActiveId() {
        try { return core.swap.detectActiveId(); }
        catch (java.io.IOException e) { throw new IllegalStateException(e); }
    }

    /** The one usage widget for every lane (card and floating window) when {@link CcaccSettings#unifiedWidget()}; else the old paid {@link #widget}. */
    LaneWidget laneWidget;
    /** Set by the app once the free gauges exist; the lane widget needs them. */
    FreeGauges freeGauges;

    void startWidget() {
        if (widget != null || laneWidget != null) return;
        if (settings.unifiedWidget() && freeGauges != null) {
            laneWidget = new LaneWidget(this, freeGauges, () -> settings.lanes());
            laneWidget.start();
            return;
        }
        widget = new UsageWidget().hostedBy(core.usageSource, this::liveActiveId, () -> TrayText.autoOrOff(watcher == null ? null : watcher.mode()))
                .onActivate(id -> SwitchConfirm.ask(this, id));
        widget.start(new Stage());
    }

    void stopWidget() {
        if (laneWidget != null) { laneWidget.stop(); laneWidget = null; }
        if (widget == null) return;
        widget.shutdown();
        widget = null;
    }

    boolean widgetOn() { return widget != null || laneWidget != null; }

    boolean cardOn() { return laneWidget != null ? laneWidget.cardOn() : widget != null && widget.taskbarOn(); }

    boolean floatingOn() { return laneWidget != null ? laneWidget.floatingOn() : widget != null && widget.floatingOn(); }

    void card(boolean on) { if (laneWidget != null) laneWidget.card(on); else if (widget != null) widget.taskbar(on); }

    void floating(boolean on) { if (laneWidget != null) laneWidget.floating(on); else if (widget != null) widget.floating(on); }

    /** Opens (or closes) the floating usage window; {@code freeLane} puts the free lane in front. Starts the widget first when it is off. FX thread. */
    void toggleUsageWindow(boolean freeLane) {
        if (!widgetOn()) widget(true);
        var w = laneWidget;
        if (w != null) { w.window.tab.showKind(freeLane); w.window.toggle(); return; }
        if (widget != null) widget.floating(!widget.floatingOn());
    }

    void widget(boolean on) {
        settings.widget(on);
        store.save(settings);
        if (on) startWidget(); else stopWidget();
    }

    // ---- local proxy

    /** Starts the proxy on the port of its own settings; says why when it cannot (usually the port is taken). */
    void startServer() {
        try {
            var s = new SettingsManager().load();
            server.start(s.port(), s.usageRefreshIntervalSecs());
            serverProblem = null;
        } catch (IOException | jakarta.xml.bind.JAXBException e) {
            serverProblem = e.getMessage();
            System.err.println("ccacc: local server did not start: " + e);
        }
    }

    void stopServer() {
        server.stop();
        serverProblem = null;
    }

    void server(boolean on) {
        settings.server(on);
        store.save(settings);
        if (on) startServer(); else stopServer();
    }

    // ---- gate

    void startGate() {
        try {
            gate.start(settings.gatePort(), GateService.RETENTION_DAYS);
            gateProblem = null;
        } catch (IOException e) {
            gateProblem = e.getMessage();
            System.err.println("ccacc: gate did not start: " + e);
        }
    }

    void stopGate() {
        gate.stop();
        gateProblem = null;
    }

    void gate(boolean on) {
        settings.gate(on);
        store.save(settings);
        if (on) startGate(); else stopGate();
    }

    // ---- relay (phase 2): the outward link that brings remote callers to the gate

    void startRelay() {
        if (relay != null) return;
        try {
            var cfg = RelayConfig.standard();
            var url = cfg.url().orElseThrow(() -> new IllegalStateException("no relay address: ccacc gate relay url <address>"));
            var secret = cfg.secret().orElseThrow(() -> new IllegalStateException("no provider secret: ccacc gate relay secret"));
            relay = new ccsuite.ccrelay.RelayAgent(java.net.URI.create(url), secret,
                    java.net.URI.create("http://127.0.0.1:" + settings.gatePort()), Math.max(1, settings.relayWorkers())).start();
            relayProblem = null;
        } catch (Exception e) {
            relayProblem = e.getMessage();
            System.err.println("ccacc: relay did not start: " + e.getMessage());
        }
    }

    void stopRelay() {
        if (relay != null) relay.close();
        relay = null;
        relayProblem = null;
    }

    void relay(boolean on) {
        settings.relay(on);
        store.save(settings);
        if (on) startRelay(); else stopRelay();
    }

    /** Starts what the settings say, minus what this run was told to leave out (--no-watch, --no-widget, --no-server). */
    void startConfigured(java.util.List<String> args) {
        if (settings.watch() && !args.contains("--no-watch")) startWatch();
        if (settings.widget() && !args.contains("--no-widget")) startWidget();
        if (settings.server() && !args.contains("--no-server")) startServer();
        if (settings.gate() && !args.contains("--no-gate")) startGate();
        if (settings.relay() && !args.contains("--no-relay")) startRelay();
        if (settings.lanes().enabled() && !args.contains("--no-lanes") && lanes != null) lanes.start();
    }

    void stopAll() {
        stopWatch();
        stopWidget();
        stopServer();
        if (lanes != null) lanes.stop();
        stopRelay();
        stopGate();
    }
}
