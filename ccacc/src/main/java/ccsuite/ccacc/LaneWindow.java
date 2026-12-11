package ccsuite.ccacc;

import module java.base;
import javafx.scene.Scene;
import javafx.scene.input.KeyCode;
import javafx.scene.input.KeyEvent;
import javafx.stage.Stage;

/**
 * The floating usage window, the same widget as everywhere else: the lane circles on the left and the usage of the chosen lane beside them ({@link UsageTab}), on top of other
 * windows. It has panes of its own (a node lives in one window only), shows while it is open and stops when it is closed, and remembers where it was left.
 */
final class LaneWindow {

    final Parts parts;
    final Stage stage = new Stage();
    final UsageTab tab;
    final Path memory;

    LaneWindow(Parts parts, FreeGauges gauges, Supplier<LaneSettings> limits, Path memory) {
        this.parts = parts;
        this.memory = memory;
        tab = new UsageTab(parts, new PaidPane(parts, parts.bridge), new FreePane(gauges, limits));
        var scene = new Scene(tab, 460, 600);
        scene.addEventFilter(KeyEvent.KEY_PRESSED, e -> {
            if (e.getCode() == KeyCode.ESCAPE) { stage.hide(); return; }
            if (e.isShiftDown() || e.isControlDown() || e.isAltDown() || e.isMetaDown()) return;
            tab.keys().stream().filter(k -> k.key() == e.getCode()).findFirst().ifPresent(k -> { e.consume(); k.run().run(); });
        });
        stage.setScene(scene);
        stage.setTitle("ccacc usage");
        stage.setAlwaysOnTop(parts.settings.usageWindowOnTop());
        stage.getIcons().setAll(FxImages.windowIcons());
        stage.setOnShown(e -> tab.start());
        stage.setOnHidden(e -> { remember(); tab.stop(); });
        WindowMemory.load(memory).ifPresent(s -> {
            stage.setWidth(Math.max(300, s.width())); stage.setHeight(Math.max(300, s.height()));
            if (WindowMemory.onScreen(s, javafx.stage.Screen.getScreens().stream().map(javafx.stage.Screen::getVisualBounds).toList())) { stage.setX(s.x()); stage.setY(s.y()); }
        });
    }

    void remember() { WindowMemory.save(memory, new WindowMemory.Saved(stage.getX(), stage.getY(), stage.getWidth(), stage.getHeight(), 0)); }

    void onTop(boolean on) { stage.setAlwaysOnTop(on); }

    boolean shown() { return stage.isShowing(); }

    void show() { if (!stage.isShowing()) stage.show(); stage.toFront(); }

    void hide() { stage.hide(); }

    void toggle() { if (stage.isShowing()) hide(); else show(); }
}
