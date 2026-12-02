package ccsuite.taskbarslot.tray;

/**
 * Where the cards go on a Windows 11 taskbar: in a strip at its far end (below the clock on a vertical taskbar, right of it on a horizontal one) that the
 * taskbar gives up for them (see {@link TrayRoom}). Only the cards on show take room; they fill the strip edge to edge, the first one nearest the clock. A card
 * is 101 x 47 units at 96 dpi: on a vertical taskbar it takes the full width and 47 units of height, on a horizontal one the full height and 101 units of width.
 */
public final class TrayPlace {
    public static final int UNIT_W = 101, UNIT_H = 47;

    private TrayPlace() {}

    static int px(int units, int dpi) { return Math.round(units * dpi / 96f); }

    /** Pixels the taskbar gives up for {@code count} cards, along its length. */
    public static int room(boolean vertical, int dpi, int count) { return count * px(vertical ? UNIT_H : UNIT_W, dpi); }

    /** {x, y, width, height} in the taskbar's client coordinates of card {@code index} of the {@code count} cards on show. */
    public static int[] rect(int barW, int barH, boolean vertical, int dpi, int count, int index) {
        var start = (vertical ? barH : barW) - room(vertical, dpi, count) + room(vertical, dpi, index);
        return vertical ? new int[]{0, start, barW, px(UNIT_H, dpi)} : new int[]{start, 0, px(UNIT_W, dpi), barH};
    }

    public static int[] rect(TrayBar bar, int count, int index) { return rect(bar.w(), bar.h(), bar.vertical(), bar.dpi(), count, index); }
}
