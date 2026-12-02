package ccsuite.taskbarslot.tray;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class TrayPlaceTest {
    @Test void onAVerticalTaskbarTheCardsFillAStripAtTheBottomFirstCardNearestTheClock() {
        assertEquals(177, TrayPlace.room(true, 120, 3));
        assertArrayEquals(new int[]{0, 903, 200, 59}, TrayPlace.rect(200, 1080, true, 120, 3, 0));
        assertArrayEquals(new int[]{0, 962, 200, 59}, TrayPlace.rect(200, 1080, true, 120, 3, 1));
        assertArrayEquals(new int[]{0, 1021, 200, 59}, TrayPlace.rect(200, 1080, true, 120, 3, 2));
        assertArrayEquals(new int[]{0, 1021, 200, 59}, TrayPlace.rect(200, 1080, true, 120, 1, 0));
    }

    @Test void onAHorizontalTaskbarTheyFillAStripAtTheRightEnd() {
        assertEquals(378, TrayPlace.room(false, 120, 3));
        assertArrayEquals(new int[]{1542, 0, 126, 60}, TrayPlace.rect(1920, 60, false, 120, 3, 0));
        assertArrayEquals(new int[]{1794, 0, 126, 60}, TrayPlace.rect(1920, 60, false, 120, 3, 2));
    }

    @Test void theLastCardAlwaysEndsAtTheEndOfTheTaskbarAndNoCardsTakeNoRoom() {
        for (var n = 1; n <= 5; n++) {
            var r = TrayPlace.rect(200, 1080, true, 144, n, n - 1);
            assertEquals(1080, r[1] + r[3]);
        }
        assertEquals(0, TrayPlace.room(true, 120, 0));
    }
}
