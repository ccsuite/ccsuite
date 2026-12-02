package ccsuite.usagetracker.taskbar;

import module java.base;
import javafx.animation.PauseTransition;
import javafx.scene.control.Label;
import javafx.stage.Popup;
import javafx.stage.Screen;
import javafx.stage.Stage;
import javafx.stage.StageStyle;
import javafx.stage.Window;
import ccsuite.usagetracker.model.AccountUsage;
import ccsuite.usagetracker.ui.UsageDetails;

/**
 * The details popup of a card, shown half a second after the mouse rests on it. A JavaFX Tooltip is not used: it appears only for a focused window, and a card
 * never takes the focus. A Popup needs an owner window: the card's own window in the band, or (on the Windows 11 taskbar, where the card is no JavaFX window)
 * an invisible utility window that has no taskbar button.
 */
final class CardHover {
    final Supplier<Window> owner;
    final Supplier<AccountUsage> page;
    final Label text = new Label();
    final Popup popup = new Popup();
    final PauseTransition wait = new PauseTransition(javafx.util.Duration.millis(500));
    final double[] at = new double[2];

    CardHover(Supplier<Window> owner, Supplier<AccountUsage> page) {
        this.owner = owner;
        this.page = page;
        text.setStyle(UsageDetails.POPUP_STYLE);
        popup.getContent().add(text);
        wait.setOnFinished(e -> show());
    }

    void moved(double screenX, double screenY) {
        at[0] = screenX;
        at[1] = screenY;
        if (!popup.isShowing()) wait.playFromStart();
    }

    void hide() {
        wait.stop();
        popup.hide();
    }

    void show() {
        var o = owner.get();
        if (o == null) return;
        text.setText(UsageDetails.text(page.get()));
        popup.show(o, at[0] + 14, at[1] - 10);
        var b = Screen.getScreensForRectangle(at[0], at[1], 1, 1).stream().findFirst().orElse(Screen.getPrimary()).getVisualBounds();
        popup.setX(Math.max(b.getMinX(), Math.min(popup.getX(), b.getMaxX() - popup.getWidth())));
        popup.setY(Math.max(b.getMinY(), Math.min(popup.getY(), b.getMaxY() - popup.getHeight())));
    }

    static Stage hidden;

    /** An owner for popups that is never seen: a utility window (no taskbar button), fully transparent, off the screen. */
    static Stage hiddenOwner() {
        if (hidden != null) return hidden;
        hidden = new Stage(StageStyle.UTILITY);
        hidden.setOpacity(0);
        hidden.setWidth(1);
        hidden.setHeight(1);
        hidden.setX(-32000);
        hidden.setY(-32000);
        hidden.show();
        return hidden;
    }
}
