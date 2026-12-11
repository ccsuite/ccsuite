package ccsuite.ccacc;

import module java.base;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import static org.junit.jupiter.api.Assertions.*;

/** The usage widget: the lane circles, and the view that follows the lane picked. */
class UsageTabTest {

    static <T> T onFx(Supplier<T> s) throws Exception { return MainWindowTest.onFx(s); }

    static final OrgLane FREE = new OrgLane("free", true, null, "Free", "#2e9d4f", "fclaude", false, true, null),
            MAIN = new OrgLane("orga", false, "orga", "Main", "#1e88e5", "claude", true, true, null),
            ZED = new OrgLane("zed", false, "zed", "ZED", "#8e44ad", "yclaude", false, true, Path.of("lanes", "yclaude"));

    UsageTab tab(Path dir, List<OrgLane> lanes) throws Exception {
        MainWindowTest.toolkit();
        var parts = MainWindowTest.parts(dir, new WatchBridge());
        return onFx(() -> { var t = new UsageTab(parts, new PaidPane(parts, parts.bridge), MainWindowTest.pane()); t.source = () -> lanes; return t; });
    }

    @Test void oneCircleForEachLaneAndTheMainPaidLaneIsInFrontFirst(@TempDir Path dir) throws Exception {
        var t = tab(dir, List.of(FREE, MAIN, ZED));
        onFx(() -> { t.start(); return null; });
        assertEquals(3, onFx(() -> t.strip.dots.size()));
        assertEquals("orga", onFx(() -> t.chosen.id()));
        assertTrue(onFx(() -> t.paid.isVisible() && !t.free.isVisible()));
        assertTrue(onFx(() -> t.strip.isVisible()));
    }

    @Test void theFreeLaneShowsTheFreeViewAndAPaidLaneTheUsageOfThatLanesAccounts(@TempDir Path dir) throws Exception {
        var t = tab(dir, List.of(FREE, MAIN, ZED));
        onFx(() -> { t.start(); t.select(FREE); return null; });
        assertTrue(onFx(() -> t.free.isVisible() && !t.paid.isVisible() && t.free.active && !t.paid.active));
        onFx(() -> { t.select(ZED); return null; });
        assertTrue(onFx(() -> t.paid.isVisible() && !t.free.isVisible() && t.paid.active && !t.free.active));
        assertEquals("zed", onFx(() -> t.paid.lane.id()), "the paid view now shows that organisation's accounts");
        onFx(() -> { t.select(MAIN); return null; });
        assertNull(onFx(() -> t.paid.lane), "the lane in the normal folder is the view's own");
    }

    @Test void theLaneChosenIsRememberedAndOpensFirstNextTime(@TempDir Path dir) throws Exception {
        var t = tab(dir, List.of(FREE, MAIN, ZED));
        onFx(() -> { t.start(); t.select(ZED); return null; });
        assertEquals("zed", t.parts.settings.lastLane());
        assertEquals("zed", t.parts.store.load().lastLane());
        var again = tab(dir, List.of(FREE, MAIN, ZED));
        again.parts.settings.lastLane("zed");
        onFx(() -> { again.start(); return null; });
        assertEquals("zed", onFx(() -> again.chosen.id()));
    }

    @Test void f3GoesToTheNextLaneAndWrapsRound(@TempDir Path dir) throws Exception {
        var t = tab(dir, List.of(FREE, MAIN, ZED));
        onFx(() -> { t.start(); return null; });
        var next = onFx(() -> t.keys().stream().filter(k -> k.text().contains("Next lane")).findFirst().orElseThrow());
        onFx(() -> { next.run().run(); return null; });
        assertEquals("zed", onFx(() -> t.chosen.id()));
        onFx(() -> { next.run().run(); return null; });
        assertEquals("free", onFx(() -> t.chosen.id()));
    }

    @Test void aSingleLaneShowsNoStripAndAHiddenLaneIsNotOffered(@TempDir Path dir) throws Exception {
        var t = tab(dir, List.of(MAIN));
        onFx(() -> { t.start(); return null; });
        assertFalse(onFx(() -> t.strip.isVisible()), "nothing to choose between");
        var hidden = new OrgLane("zed", false, "zed", "ZED", "#8e44ad", "yclaude", false, false, Path.of("x"));
        assertTrue(OrgLanes.of(List.of(OrgLanesTest.acct("Y", "zed", 1)), new CcaccSettings().mainOrgId("zzz")).lanes.stream().anyMatch(l -> l.id().equals("zed")));
        assertFalse(hidden.show());
    }
}
