package ccsuite.ccacc;

import module java.base;
import javafx.scene.input.KeyCode;
import javafx.scene.layout.*;

/**
 * Free and paid usage in ONE widget: the lane strip on the left (free, the main paid lane, one circle for each other organisation) and, beside it, the usage of the chosen lane,
 * the free view for the free lane and the paid view (that lane's accounts, its watcher, its switch buttons) for a paid one. The lane last chosen is remembered. One lane alone shows no strip.
 */
final class UsageTab extends HBox implements Page {

    final Parts parts;
    final PaidPane paid;
    final FreePane free;
    final LaneStrip strip = new LaneStrip();
    final StackPane body = new StackPane();
    OrgLane chosen;
    boolean active;

    UsageTab(Parts parts, PaidPane paid, FreePane free) {
        super(0);
        this.parts = parts; this.paid = paid; this.free = free;
        body.getChildren().addAll(paid, free);
        HBox.setHgrow(body, Priority.ALWAYS);
        getChildren().addAll(strip, body);
        strip.onSelect = this::select;
    }

    /** The lanes shown: all that are not hidden (a machine without accounts loaded has just the paid view). */
    /** Where the lanes come from; a test sets its own. */
    Supplier<List<OrgLane>> source = this::currentLanes;

    List<OrgLane> lanes() { return source.get(); }

    List<OrgLane> currentLanes() {
        var all = new ArrayList<>((parts.core == null ? OrgLanes.of(List.of(), parts.settings) : parts.core.lanes()).lanes);
        if (all.stream().noneMatch(OrgLane::paid)) all.add(PLACEHOLDER);   // no paid account yet: the paid view is still where its "nothing read yet" note is
        return all.stream().filter(OrgLane::show).toList();
    }

    static final OrgLane PLACEHOLDER = new OrgLane("main", false, "", "Main", "#1e88e5", "claude", true, true, null);

    /** The lane first shown: the one last chosen, else the main paid lane, else the first. */
    OrgLane initial(List<OrgLane> lanes) {
        return lanes.stream().filter(l -> l.id().equals(parts.settings.lastLane())).findFirst()
                .or(() -> lanes.stream().filter(l -> l.main() || l.paid() && l.configDir() == null).findFirst()).or(() -> lanes.stream().findFirst()).orElse(null);
    }

    void select(OrgLane l) {
        chosen = l;
        if (l != null && !l.id().equals(parts.settings.lastLane())) { parts.settings.lastLane(l.id()); parts.store.save(parts.settings); }
        var isFree = l != null && l.free();
        paid.setVisible(!isFree); paid.setManaged(!isFree);
        free.setVisible(isFree); free.setManaged(isFree);
        if (!isFree) paid.lane(l != null && l.configDir() == null ? null : l);
        if (active) { if (isFree) { paid.stop(); free.start(); } else { free.stop(); paid.start(); } }
        strip.show(lanes(), l == null ? null : l.id());
    }

    @Override public void start() {
        active = true;
        var lanes = lanes();
        if (chosen == null || lanes.stream().noneMatch(l -> l.id().equals(chosen.id()))) chosen = initial(lanes);
        else chosen = lanes.stream().filter(l -> l.id().equals(chosen.id())).findFirst().orElse(chosen);   // its colour or name may have changed
        select(chosen);
        if (chosen != null && chosen.free()) free.start(); else paid.start();
    }

    @Override public void stop() { active = false; paid.stop(); free.stop(); }

    @Override public List<KeyAction> keys() {
        var own = chosen != null && chosen.free() ? free.keys() : paid.keys();
        var all = new ArrayList<>(own);
        all.add(new KeyAction(KeyCode.F3, "Next lane", () -> { var n = strip.next(chosen == null ? null : chosen.id()); if (n != null) select(n); }));
        return all;
    }

    /** {@code ccacc window paid|free}: the lane of that kind. */
    void showKind(boolean freeLane) {
        var l = lanes().stream().filter(x -> freeLane ? x.free() : x.main()).findFirst().orElse(null);
        if (l != null) select(l);
    }
}
