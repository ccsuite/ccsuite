package ccsuite.taskbarslot.tray;

/**
 * Where the cards go on a Windows 11 taskbar: only the cards that are there take room, stacked against the notification area, the first one farthest from it.
 * On a vertical taskbar they fill its width and stand above the notification area; on a horizontal one they sit to its left. A card is 101 x 47 units at
 * 96 dpi, as in the band.
 */
public final class TrayPlace {
    public static final int UNIT_W = 101, UNIT_H = 47, GAP = 4;

    private TrayPlace() {}

    static int px(int units, int dpi) { return Math.round(units * dpi / 96f); }

    /** {x, y, width, height} in the taskbar's client coordinates of card {@code index} of the {@code count} cards on show. */
    public static int[] rect(int barW, int barH, int[] tray, boolean vertical, int dpi, int count, int index) {
        var gap = px(GAP, dpi);
        if (vertical) {
            var h = px(UNIT_H, dpi);
            var bottom = tray[1] - gap;
            return new int[]{gap, bottom - (count - index) * (h + gap) + gap, barW - 2 * gap, h};
        }
        var h = Math.min(barH - 2 * gap, px(UNIT_H, dpi));
        var w = px(UNIT_W, dpi);
        var right = tray[0] - gap;
        return new int[]{right - (count - index) * (w + gap) + gap, (barH - h) / 2, w, h};
    }

    public static int[] rect(TrayBar bar, int count, int index) { return rect(bar.w(), bar.h(), bar.tray(), bar.vertical(), bar.dpi(), count, index); }
}
