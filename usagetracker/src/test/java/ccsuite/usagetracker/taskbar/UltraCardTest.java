package ccsuite.usagetracker.taskbar;

import ccsuite.base.model.CCAPICredential;
import ccsuite.base.model.Usage;
import ccsuite.base.model.UsageData;
import ccsuite.usagetracker.model.AccountUsage;
import ccsuite.usagetracker.ui.UsageDetails;
import org.junit.jupiter.api.Test;

import java.time.OffsetDateTime;

import static org.junit.jupiter.api.Assertions.*;

/** An Ultra account has no 5-hour window and a Fable weekly limit: its card shows the Fable row, every other card is unchanged. Invented numbers. */
class UltraCardTest {

    static AccountUsage page(boolean five, boolean fable) {
        var d = new UsageData().sevenDay(new Usage().utilization(41).resetsAt(OffsetDateTime.now().plusDays(3)));
        if (five) d.fiveHour(new Usage().utilization(10).resetsAt(OffsetDateTime.now().plusHours(2)));
        if (fable) d.fable(new Usage().utilization(62).resetsAt(OffsetDateTime.now().plusDays(3)));
        return new AccountUsage(new CCAPICredential().id("UL1").tier(20).active(true), d);
    }

    @Test void onlyAnAccountWithoutFiveHourButWithFableGetsTheFableCard() {
        var v = new CardView();
        assertTrue(v.ultra(page(false, true)));
        assertFalse(v.ultra(page(true, true)), "a window of five hours: the normal card");
        assertFalse(v.ultra(page(false, false)), "no Fable limit: the normal card");
        assertFalse(v.ultra(null));
        v.fableRow = false;
        assertFalse(v.ultra(page(false, true)), "switched off in the settings");
    }

    @Test void theHoverNamesTheFableLimitAndSaysThereIsNoFiveHourWindow() {
        var t = UsageDetails.text(page(false, true));
        assertTrue(t.contains("Fable weekly limit"));
        assertTrue(t.contains("none on this plan"));
        assertFalse(UsageDetails.text(page(true, false)).contains("Fable"));
    }

    @Test void theFableGlowStopsAfterFifteenMinutesWithoutUse() {
        var v = new CardView();
        var t = 1_000_000L;
        assertFalse(v.fableLive("u", 50, t), "first sight: nothing known about use yet");
        assertTrue(v.fableLive("u", 51, t + 1000), "usage moved: glowing");
        assertTrue(v.fableLive("u", 51, t + 14 * 60_000), "still inside 15 minutes");
        assertFalse(v.fableLive("u", 51, t + 16 * 60_000), "unused for 15 minutes: the glow stops");
        assertTrue(v.fableLive("u", 52, t + 17 * 60_000), "used again: glows again");
    }
}
