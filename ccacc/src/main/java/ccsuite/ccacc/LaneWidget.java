package ccsuite.ccacc;

import module java.base;
import ccsuite.usagetracker.config.SettingsManager;
import ccsuite.usagetracker.ui.UsageWidget;

/**
 * The usage widget of ccacc, one for every lane: the taskbar card ({@link LaneCardFeed}, Windows, when the card setting is on) and the floating window ({@link LaneWindow}, when
 * the floating setting is on), both with the lane circles. The card and floating settings are the usage widget's own (the same file), so the Parts window and the old widget share them.
 * FX thread.
 */
final class LaneWidget {

    final Parts parts;
    final LaneCardFeed card;
    final LaneWindow window;
    boolean cardOn;

    LaneWidget(Parts parts, FreeGauges gauges, Supplier<LaneSettings> limits) {
        this.parts = parts;
        card = new LaneCardFeed(parts, gauges, limits);
        window = new LaneWindow(parts, gauges, limits, Path.of(System.getProperty("user.home"), "ccsuite", "ccacc", "usage-window.json"));
    }

    static ccsuite.usagetracker.config.Settings.UISettings ui() {
        try { return new SettingsManager().load().getUiSettings(); } catch (Exception e) { return null; }
    }

    void start() {
        var ui = ui();
        if (UsageWidget.WINDOWS && ui != null && ui.taskbar()) startCard();
        if (ui == null || ui.floatingWindow()) window.show();
    }

    void startCard() {
        if (cardOn) return;
        try { card.start(); cardOn = true; }
        catch (Throwable e) { System.err.println("ccacc: no taskbar card (" + e + ")"); }
    }

    void stop() {
        if (cardOn) card.stop();
        cardOn = false;
        window.hide();
    }

    boolean cardOn() { return cardOn; }

    void card(boolean on) {
        save(u -> u.taskbar(on));
        if (on && UsageWidget.WINDOWS) startCard();
        else if (!on && cardOn) { card.stop(); cardOn = false; }
    }

    boolean floatingOn() { return window.shown(); }

    void floating(boolean on) {
        save(u -> u.floatingWindow(on));
        if (on) window.show(); else window.hide();
    }

    void save(Consumer<ccsuite.usagetracker.config.Settings.UISettings> change) {
        try { var sm = new SettingsManager(); var s = sm.load(); change.accept(s.getUiSettings()); sm.save(s); }
        catch (Exception e) { System.err.println("ccacc: the widget setting was not saved: " + e.getMessage()); }
    }
}
