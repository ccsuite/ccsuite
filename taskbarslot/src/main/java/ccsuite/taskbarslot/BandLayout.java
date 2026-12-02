package ccsuite.taskbarslot;

import module java.base;

/**
 * Where a card sits inside the band: slots stacked down a vertical taskbar and side by side along a horizontal one. A slot is {@link #UNIT_W} x {@link #UNIT_H}
 * card units unless its card says otherwise; the band is shared in proportion to the slots' lengths.
 */
public final class BandLayout {
    public static final int UNIT_W = 101, UNIT_H = 44, MIN_UNITS = 8, MAX_UNITS = 400;

    private BandLayout() {}

    /** {x, y, width, height} of slot {@code index} of {@code cards} equal slots in a band of {@code w} by {@code h}. */
    public static int[] target(int w, int h, boolean vertical, int cards, int index) { return target(w, h, vertical, cards, index, 1); }

    /** The same for a card that spans {@code span} slots from {@code index}; a card spanning the whole band fills it exactly. */
    public static int[] target(int w, int h, boolean vertical, int cards, int index, int span) {
        var full = span >= cards;
        return vertical
            ? new int[]{0, full ? 0 : h / cards * index, w, full ? h : h / cards * span}
            : new int[]{full ? 0 : w / cards * index, 0, full ? w : w / cards * span, h};
    }

    /** The same for slots of the given lengths (in units, along the band); slots all of one length give exactly the numbers of equal slots. */
    public static int[] target(int w, int h, boolean vertical, int[] lengths, int index, int span) {
        if (Arrays.stream(lengths).distinct().count() <= 1) return target(w, h, vertical, lengths.length, index, span);
        var len = vertical ? h : w;
        var total = Arrays.stream(lengths).sum();
        var from = len * (long) Arrays.stream(lengths, 0, index).sum() / total;
        var to = index + span >= lengths.length ? len : len * (long) Arrays.stream(lengths, 0, index + span).sum() / total;
        return vertical ? new int[]{0, (int) from, w, (int) (to - from)} : new int[]{(int) from, 0, (int) (to - from), h};
    }

    static int clamp(int units, int otherwise) { return units <= 0 ? otherwise : Math.max(MIN_UNITS, Math.min(MAX_UNITS, units)); }
}
