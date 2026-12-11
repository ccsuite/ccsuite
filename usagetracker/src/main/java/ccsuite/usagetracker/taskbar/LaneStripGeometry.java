package ccsuite.usagetracker.taskbar;

/** Where the lane circles sit on the card: a column on the left, centred vertically, evenly spaced; and which one a press at (x, y) lands on. Pure arithmetic, so it is tested without a screen. */
final class LaneStripGeometry {

    static final double WIDTH = 13, MAX_PITCH = 14, MAX_R = 5;

    /** Distance between two circle centres for n circles on a card h high. */
    static double pitch(int n, double h) { return Math.min(MAX_PITCH, (h - 4) / n); }

    static double radius(int n, double h) { return Math.min(MAX_R, pitch(n, h) * 0.38); }

    /** The y of the centre of circle i of n. */
    static double centre(int i, int n, double h) { return h / 2 + (i - (n - 1) / 2.0) * pitch(n, h); }

    /** The circle a press at (x, y) lands on, or -1 (outside the strip, or between circles on no button). */
    static int at(double x, double y, int n, double h) {
        if (n < 2 || x < 0 || x >= WIDTH) return -1;
        for (var i = 0; i < n; i++) if (Math.abs(y - centre(i, n, h)) <= pitch(n, h) / 2) return i;
        return -1;
    }

    private LaneStripGeometry() {}
}
