package ccsuite.taskbarslot.tray;

import module java.base;

/**
 * Where the cards go on a Windows 11 taskbar: in a strip at its far end (below the clock on a vertical taskbar, right of it on a horizontal one) that the
 * taskbar gives up for them (see {@link TrayRoom}). Only the cards on show take room; they fill the strip edge to edge, the first one nearest the clock. Each
 * card has its own size in units at 96 dpi (ccacc's are 101 x 47, cgw's 101 x 27): on a vertical taskbar it takes the full width and its own height, on a
 * horizontal one the full height and its own width.
 */
public final class TrayPlace {
    public static final int UNIT_W = 101, UNIT_H = 47;

    private TrayPlace() {}

    static int px(int units, int dpi) { return Math.round(units * dpi / 96f); }

    /** Pixels the taskbar gives up for cards of these lengths (in units, along the taskbar). */
    public static int room(int dpi, int... lengths) { return Arrays.stream(lengths).map(u -> px(u, dpi)).sum(); }

    /** {x, y, width, height} in the taskbar's client coordinates of card {@code index} among cards of these lengths. */
    public static int[] rect(int barW, int barH, boolean vertical, int dpi, int[] lengths, int index) {
        var start = (vertical ? barH : barW) - room(dpi, lengths) + room(dpi, Arrays.copyOf(lengths, index));
        var size = px(lengths[index], dpi);
        return vertical ? new int[]{0, start, barW, size} : new int[]{start, 0, size, barH};
    }

    public static int[] rect(TrayBar bar, int[] lengths, int index) { return rect(bar.w(), bar.h(), bar.vertical(), bar.dpi(), lengths, index); }
}
