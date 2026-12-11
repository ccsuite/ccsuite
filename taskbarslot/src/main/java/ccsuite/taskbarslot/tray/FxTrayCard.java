package ccsuite.taskbarslot.tray;

import module java.base;
import javafx.scene.SnapshotParameters;
import javafx.scene.canvas.Canvas;
import javafx.scene.image.PixelFormat;
import javafx.scene.paint.Color;
import javafx.scene.transform.Transform;
import ccsuite.taskbarslot.SlotState;

/**
 * A JavaFX canvas as a card on the Windows 11 taskbar: the canvas never goes into a window; it is sized to the card (in units, at the taskbar's scale), drawn
 * by its owner, and its picture is pushed to the card window. Mouse positions reach the owner in canvas units. Everything on the JavaFX application thread.
 */
public final class FxTrayCard {
    final Canvas canvas;
    final Runnable draw;
    final TrayCard card;

    /** {@code draw} paints the canvas at its current size; {@code input} gets the mouse with x and y in canvas units. */
    public FxTrayCard(String title, int order, Canvas canvas, Runnable draw, Consumer<TrayEvent> input) { this(title, order, TrayPlace.UNIT_W, TrayPlace.UNIT_H, canvas, draw, input); }

    /** A card of its own size in units (for example 101 x 27); on a vertical taskbar it is as wide as the taskbar and {@code unitH} high. */
    public FxTrayCard(String title, int order, int unitW, int unitH, Canvas canvas, Runnable draw, Consumer<TrayEvent> input) {
        this.canvas = canvas;
        this.draw = draw;
        this.card = new TrayCard(title, order, unitW, unitH, e -> input.accept(units(e)));
    }

    TrayEvent units(TrayEvent e) {
        var s = card.scale();
        return new TrayEvent(e.kind(), (int) Math.round(e.x() / s), (int) Math.round(e.y() / s), (int) Math.round(e.screenX() / s), (int) Math.round(e.screenY() / s), e.wheel());
    }

    /** One beat: keeps the card on the taskbar, sized, drawn and shown. */
    public SlotState tick() {
        var state = card.tick();
        if (!card.embedded()) return state;
        var s = card.scale();
        var size = card.size();
        var w = size[0] / s;
        var h = size[1] / s;
        if (Math.abs(canvas.getWidth() - w) > 0.01 || Math.abs(canvas.getHeight() - h) > 0.01) { canvas.setWidth(w); canvas.setHeight(h); }
        draw.run();
        show();
        return state;
    }

    /** Pushes the canvas as it is now to the card (call after drawing between beats). */
    public void show() {
        if (!card.embedded()) return;
        var p = new SnapshotParameters();
        p.setFill(Color.TRANSPARENT);
        p.setTransform(Transform.scale(card.scale(), card.scale()));
        var img = canvas.snapshot(p, null);
        var w = (int) img.getWidth();
        var h = (int) img.getHeight();
        var px = new int[w * h];
        img.getPixelReader().getPixels(0, 0, w, h, PixelFormat.getIntArgbPreInstance(), px, 0, w);
        card.paint(px, w, h);
    }

    public boolean embedded() { return card.embedded(); }

    public double scale() { return card.scale(); }

    public void release() { card.release(); }
}
