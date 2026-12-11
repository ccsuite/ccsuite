package ccsuite.taskbarslot.tray;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class TrayPlaceTest {
    static final int[] THREE = {47, 47, 27};

    @Test void onAVerticalTaskbarTheCardsFillAStripAtTheBottomEachAsHighAsItsOwnSize() {
        assertEquals(152, TrayPlace.room(120, THREE));
        assertArrayEquals(new int[]{0, 928, 200, 59}, TrayPlace.rect(200, 1080, true, 120, THREE, 0));
        assertArrayEquals(new int[]{0, 987, 200, 59}, TrayPlace.rect(200, 1080, true, 120, THREE, 1));
        assertArrayEquals(new int[]{0, 1046, 200, 34}, TrayPlace.rect(200, 1080, true, 120, THREE, 2));
    }

    @Test void onAHorizontalTaskbarTheyFillAStripAtTheRightEndEachAsWideAsItsOwnSize() {
        var wide = new int[]{101, 101, 101};
        assertEquals(378, TrayPlace.room(120, wide));
        assertArrayEquals(new int[]{1542, 0, 126, 60}, TrayPlace.rect(1920, 60, false, 120, wide, 0));
        assertArrayEquals(new int[]{1794, 0, 126, 60}, TrayPlace.rect(1920, 60, false, 120, wide, 2));
    }

    @Test void theLastCardAlwaysEndsAtTheEndOfTheTaskbarAndNoCardsTakeNoRoom() {
        for (var n = 1; n <= 3; n++) {
            var lengths = java.util.Arrays.copyOf(THREE, n);
            var r = TrayPlace.rect(200, 1080, true, 144, lengths, n - 1);
            assertEquals(1080, r[1] + r[3]);
        }
        assertEquals(0, TrayPlace.room(120));
    }

    @Test void onAWindows10TaskbarTheStripEndsWhereTheNotificationAreaBegins() {
        assertArrayEquals(new int[]{0, 889 - 34 - 59, 152, 59}, TrayPlace.rect(152, 1080, true, 889, 120, new int[]{47, 27}, 0));
        assertArrayEquals(new int[]{0, 889 - 34, 152, 34}, TrayPlace.rect(152, 1080, true, 889, 120, new int[]{47, 27}, 1));
    }

    @Test void theSizeTravelsInTheWindowDataAndAnOldCardWithoutOneGetsTheDefault() {
        var w = new TrayWindow("second-taskbar-card", 10, 101, 27, e -> {});
        var c = OnBar.of(1, w.data(), "second-taskbar-card");
        assertEquals(10, c.order());
        assertEquals(27, c.length(true));
        assertEquals(101, c.length(false));
        assertEquals(47, OnBar.of(1, 1, "old").length(true));
    }
}
