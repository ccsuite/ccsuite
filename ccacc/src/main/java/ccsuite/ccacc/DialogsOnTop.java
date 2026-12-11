package ccsuite.ccacc;

import javafx.collections.ListChangeListener;
import javafx.scene.control.DialogPane;
import javafx.stage.Stage;
import javafx.stage.Window;

/**
 * The usage window stays on top of other windows, and a dialog opened from it or from the tray (log in again, switch account, confirm) has no owner, so it opened BEHIND it where it
 * could not be reached. Every dialog of the app is now put on top as it shows. Installed once, at start.
 */
final class DialogsOnTop {

    static boolean installed;

    static synchronized void install() {
        if (installed) return;
        installed = true;
        Window.getWindows().addListener((ListChangeListener<Window>) c -> {
            while (c.next()) for (var w : c.getAddedSubList()) if (w instanceof Stage s) { lift(s); s.showingProperty().addListener((o, was, now) -> { if (now) lift(s); }); }   // the list holds showing windows: lift now, and again if it is shown again
        });
    }

    /** A stage whose content is a dialog pane goes on top and to the front. */
    static void lift(Stage s) {
        if (s.getScene() != null && s.getScene().getRoot() instanceof DialogPane) { s.setAlwaysOnTop(true); s.toFront(); }
    }

    private DialogsOnTop() {}
}
