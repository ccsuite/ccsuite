package ccsuite.usagetracker.taskbar;

import module java.base;
import javafx.application.Platform;
import javafx.scene.Group;
import javafx.scene.Scene;
import javafx.scene.canvas.Canvas;
import javafx.scene.input.MouseEvent;
import javafx.stage.Stage;
import javafx.stage.StageStyle;
import ccsuite.taskbarslot.tray.FxTrayCard;
import ccsuite.taskbarslot.tray.TrayCard;
import ccsuite.taskbarslot.tray.TrayEvent;
import ccsuite.usagetracker.model.AccountUsage;
import ccsuite.usagetracker.ui.GlowPulse;

/**
 * The usage card in the taskbar. On a Windows 10 / ExplorerPatcher taskbar it is a JavaFX window parented into the slot DLL's band; on the Windows 11 taskbar
 * it is a card window of its own in a strip the taskbar gives up at its far end ({@link FxTrayCard}), drawn from the same canvas. Create and call start() on the FX thread.
 */
public final class TaskbarCard {
    static final String TITLE = "ccu-taskbar-card", FREE_TITLE = "ccu-free-taskbar-card";

    final Canvas canvas = new Canvas(101, 47);
    final CardView view = new CardView();
    final String title;
    final boolean free;
    final Slot slot;
    ScheduledExecutorService timer;
    Stage stage;
    CardHover hover;
    FxTrayCard tray;
    volatile List<AccountUsage> latest = List.of();
    volatile AccountUsage latestAll;
    /** What the card is showing: the free accounts (ALL first, no active account) or the paid ones. The slot a card sits in is fixed; its content can change with the lane. */
    volatile boolean showFree;

    /** The usage card of the Claude Code accounts. */
    public TaskbarCard() { this(TITLE, false); }

    private TaskbarCard(String title, boolean free) {
        this.title = title; this.free = free;
        this.slot = new Slot(title, free);
        view.freeStyle = free;
        showFree = free;
        canvas.addEventHandler(MouseEvent.MOUSE_MOVED, e -> { if (hover != null) hover.moved(e.getScreenX(), e.getScreenY()); });
        canvas.addEventHandler(MouseEvent.MOUSE_EXITED, e -> { if (hover != null) hover.hide(); });
        canvas.addEventHandler(MouseEvent.MOUSE_PRESSED, e -> { if (hover != null) hover.hide(); });
    }

    /** The card of the free accounts: same look, placed before the usage card (above it on a vertical taskbar), ALL as its first page. Fed with {@link #updateFree}. */
    public static TaskbarCard free() {
        SlotLayout.freeCard(true);
        return new TaskbarCard(FREE_TITLE, true);
    }

    public void start() {
        if (!TrayCard.route() && (!free || Slot.bandCards() == 2)) open();   // in the band the free card has no window (and so no taskbar button) until the band can hold it
        timer = Executors.newSingleThreadScheduledExecutor(r -> Thread.ofPlatform().daemon().name("taskbar-card").unstarted(r));
        timer.scheduleWithFixedDelay(() -> Platform.runLater(this::tick), 1, 1, TimeUnit.SECONDS);
        // The beat of the active account's name: a daemon thread asks for a redraw a few times a second,
        // and only when the card is showing that account (no endless JavaFX animation: it keeps the frame clock running).
        timer.scheduleWithFixedDelay(() -> { if (view.glow && embedded()) Platform.runLater(this::pulse); },
                GlowPulse.TICK_MS, GlowPulse.TICK_MS, TimeUnit.MILLISECONDS);
    }

    /** The line at the bottom of the card says auto or off from this; leave unset when there is no watcher (ccu alone). Call before {@link #start}. */
    public void modeLabel(Supplier<String> label) { view.modeLabel = label; }

    /** The glow of the active account's name on or off (the {@code glow} setting). Call before {@link #start}. */
    public void glow(boolean on) { view.glow = on; }

    /** An Ultra account's card shows its Fable row (the {@code fableRow} setting). */
    public void fableRow(boolean on) { view.fableRow = on; }

    void pulse() { if (view.currentIsActive() || view.currentHasFable()) draw(); }

    /** Called from any thread whenever ccu has new data. */
    public void update(List<AccountUsage> list) {
        latest = List.copyOf(list);
        System.out.println("  🧩 taskbar card: " + latest.size() + " account(s), " + (embedded() ? "in the taskbar" : "waiting for the taskbar slot"));
        showFree = false;
        Platform.runLater(() -> { view.set(latest); draw(); });
    }

    /** The free card's data, from any thread: the accounts, and their overall as the first page. */
    public void updateFree(List<AccountUsage> list, AccountUsage overall) {
        latest = List.copyOf(list);
        latestAll = overall;
        showFree = true;
        Platform.runLater(() -> { view.setFree(latest, latestAll); draw(); });
    }

    public boolean embedded() { return slot.embedded || tray != null && tray.embedded(); }

    public void stop() {
        if (timer != null) timer.shutdownNow();
        slot.release();
        if (tray != null) tray.release();
        if (stage != null) stage.close();
    }

    Function<AccountUsage, String> refresh;
    Consumer<AccountUsage> activate;

    /** What a press on the tier mark does: reads the page's account again now (the owner does it off the FX thread and returns the failure in words, or null; for ALL it reads every account). Silent unless it failed. */
    public void onRefresh(Function<AccountUsage, String> f) { refresh = f; }

    /** What a press on the account name does (the paid card only): the owner asks the user to confirm, then makes that account the active one. */
    public void onActivate(Consumer<AccountUsage> c) { activate = c; }

    Consumer<String> pick;

    /** Whether x (of the whole card) is over the account buttons of the card itself, past the lane strip. */
    boolean inButtons(double x) { var lx = x - view.laneOffset(); return lx >= 0 && lx < CardView.BTN; }

    /** A press anywhere on the card: on a lane circle it picks that lane, on the account buttons it does what it always did. */
    void pressAt(double x, double y) {
        var i = view.laneAt(x, y, canvas.getHeight());
        if (i >= 0) { var f = pick; if (f != null) f.accept(view.lanes.get(i).id()); return; }
        if (inButtons(x)) press(x - view.laneOffset(), y);
    }

    /** The lane circles down the card's left edge and what a press on one does (the owner then shows that lane's accounts). Fewer than two lanes: no strip. Any thread. */
    public void lanes(List<LaneDot> dots, String selected, Consumer<String> onPick) {
        pick = onPick;
        Platform.runLater(() -> { view.lanes(dots, selected); draw(); });
    }

    void press(double x, double y) {
        var a = view.current();
        switch (CardView.hit(x, y, canvas.getHeight())) {
            case NAME -> { view.lastClick = System.currentTimeMillis(); if (activate != null && !view.freeStyle && a != null && !"ALL".equals(a.credential().id())) activate.accept(a); }
            case TYPE -> { view.lastClick = System.currentTimeMillis(); reread(a); }
            case BACK -> view.page(-1);
            case FORWARD -> view.page(1);
        }
        draw();
    }

    void reread(AccountUsage a) {
        var f = refresh;
        if (f == null || a == null) return;
        Thread.ofPlatform().daemon().name("card-reread").start(() -> {
            var failure = f.apply(a);
            if (failure != null) ccsuite.usagetracker.ui.ReadFailed.show(a.credential().id(), failure);
        });
    }

    void draw() {
        view.draw(canvas.getGraphicsContext2D(), canvas.getWidth(), canvas.getHeight());
        if (tray != null) tray.show();
    }

    void paint() { view.draw(canvas.getGraphicsContext2D(), canvas.getWidth(), canvas.getHeight()); }

    void refreshView() {
        if (showFree) view.setFree(latest, latestAll); else view.set(latest);
        view.autoHome();
    }

    void tick() {
        if (TrayCard.route() || tray != null && tray.embedded()) { trayTick(); return; }
        if (tray != null) { tray.release(); tray = null; }
        if (stage == null) {   // the free card, waiting for the two-card band (or back from the Windows 11 taskbar)
            if (free && Slot.bandCards() != 2) return;
            open();
        }
        if (!slot.embedded) slot.embed();
        else if (!slot.alive()) { slot.embedded = false; stage.close(); if (free) stage = null; else open(); return; }
        else slot.place(false);
        refreshView();
        draw();
    }

    /** The Windows 11 taskbar: no JavaFX window at all; the card window takes the canvas's picture. */
    void trayTick() {
        if (stage != null) { slot.release(); slot.embedded = false; stage.close(); stage = null; }
        if (tray == null) {
            tray = new FxTrayCard(title, free ? 0 : 1, canvas, this::paint, this::input);
            hover = new CardHover(CardHover::hiddenOwner, view::current);
        }
        refreshView();
        tray.tick();
    }

    void input(TrayEvent e) {
        switch (e.kind()) {
            case MOVE -> { hot(inButtons(e.x())); hover.moved(e.screenX(), e.screenY()); }
            case LEAVE -> { hot(false); hover.hide(); }
            case PRESS -> { hover.hide(); pressAt(e.x(), e.y()); }
            case WHEEL -> { if (e.wheel() != 0) { view.page(e.wheel() < 0 ? 1 : -1); draw(); } }
            case RIGHT -> {}
        }
    }

    void hot(boolean h) { if (h != view.hot) { view.hot = h; draw(); } }

    void open() {
        stage = new Stage(StageStyle.UNDECORATED);
        stage.setTitle(title);
        stage.setX(-3000);
        stage.setY(0);
        var s = stage;
        hover = new CardHover(() -> s, view::current);
        var scene = new Scene(new Group(canvas), 101, 47);
        scene.widthProperty().addListener((o, a, w) -> { canvas.setWidth(w.doubleValue()); draw(); });
        scene.heightProperty().addListener((o, a, h) -> { canvas.setHeight(h.doubleValue()); draw(); });
        scene.setOnMouseMoved(e -> hot(inButtons(e.getX())));
        scene.setOnMouseExited(e -> hot(false));
        scene.setOnMousePressed(e -> pressAt(e.getX(), e.getY()));
        scene.setOnScroll(e -> { if (e.getDeltaY() != 0) { view.page(e.getDeltaY() < 0 ? 1 : -1); draw(); } });
        stage.setScene(scene);
        stage.show();
        draw();
    }
}
