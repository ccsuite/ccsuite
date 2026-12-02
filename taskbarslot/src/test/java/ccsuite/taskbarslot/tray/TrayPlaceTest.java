package ccsuite.taskbarslot.tray;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class TrayPlaceTest {
    /** The user's vertical taskbar on the left: 200 x 1080 px at 125 percent, notification area from y 749. */
    static final int[] LEFT_TRAY = {0, 749, 200, 1080};
    /** A stock horizontal taskbar measured on another machine: 1920 x 60 px at 125 percent, notification area from x 1574. */
    static final int[] BOTTOM_TRAY = {1574, 0, 1920, 60};

    @Test void verticalCardsStackUpFromTheNotificationAreaAndFillTheWidth() {
        assertArrayEquals(new int[]{5, 685, 190, 59}, TrayPlace.rect(200, 1080, LEFT_TRAY, true, 120, 1, 0));
        assertArrayEquals(new int[]{5, 557, 190, 59}, TrayPlace.rect(200, 1080, LEFT_TRAY, true, 120, 3, 0));
        assertArrayEquals(new int[]{5, 621, 190, 59}, TrayPlace.rect(200, 1080, LEFT_TRAY, true, 120, 3, 1));
        assertArrayEquals(new int[]{5, 685, 190, 59}, TrayPlace.rect(200, 1080, LEFT_TRAY, true, 120, 3, 2));
    }

    @Test void horizontalCardsLineUpLeftOfTheNotificationArea() {
        assertArrayEquals(new int[]{1443, 5, 126, 50}, TrayPlace.rect(1920, 60, BOTTOM_TRAY, false, 120, 1, 0));
        assertArrayEquals(new int[]{1181, 5, 126, 50}, TrayPlace.rect(1920, 60, BOTTOM_TRAY, false, 120, 3, 0));
        assertArrayEquals(new int[]{1443, 5, 126, 50}, TrayPlace.rect(1920, 60, BOTTOM_TRAY, false, 120, 3, 2));
    }

    @Test void aLowTaskbarGetsCardsAsHighAsItAllowsCentred() {
        var r = TrayPlace.rect(1366, 48, new int[]{1200, 0, 1366, 48}, false, 96, 1, 0);
        assertEquals(40, r[3]);
        assertEquals(4, r[1]);
    }

    @Test void theLastCardIsAlwaysNextToTheNotificationAreaWhateverTheCount() {
        for (var n = 1; n <= 5; n++) {
            var r = TrayPlace.rect(200, 1080, LEFT_TRAY, true, 120, n, n - 1);
            assertEquals(LEFT_TRAY[1] - 5, r[1] + r[3]);
        }
    }
}
