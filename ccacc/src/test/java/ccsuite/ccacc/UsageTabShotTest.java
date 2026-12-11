package ccsuite.ccacc;

import module java.base;
import ccsuite.oauthclient.AccountUsage;
import javafx.scene.Scene;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import static org.junit.jupiter.api.Assumptions.assumeTrue;

/** A picture of the usage widget over invented accounts, one per lane; runs only with -Dscreenshots=&lt;folder&gt;. */
class UsageTabShotTest {

    static AccountUsage usage(double five, int fiveLeftMin, double week, int weekLeftHours) { return ScreenshotsTest.usage(five, fiveLeftMin, week, weekLeftHours); }

    @Test void theWidgetOnTheMainLaneAndOnAnotherOrganisationsLane(@TempDir Path dir) throws Exception {
        assumeTrue(System.getProperty("screenshots") != null, "set -Dscreenshots=<folder>");
        ScreenshotsTest.toolkit();
        var parts = MainWindowTest.parts(dir, new WatchBridge());
        parts.bridge.usages = new LinkedHashMap<>(Map.of("ann", usage(46, 118, 31, 98), "bob", usage(8, 250, 12, 140)));
        parts.bridge.activeId = "ann";
        var zed = new WatchBridge();
        zed.usages = new LinkedHashMap<>(Map.of("kai", usage(22, 200, 9, 150)));
        zed.activeId = "kai";
        parts.laneRunner.running.put("zed", new LaneRunner.Running(UsageTabTest.ZED, zed, null));
        var tab = UsageTabTest.onFx(() -> { var t = new UsageTab(parts, new PaidPane(parts, parts.bridge), MainWindowTest.pane()); t.source = () -> List.of(UsageTabTest.FREE, UsageTabTest.MAIN, UsageTabTest.ZED); return t; });
        var scene = UsageTabTest.onFx(() -> { var s = new Scene(tab, 560, 420); var st = new javafx.stage.Stage(); st.setScene(s); st.setX(-3000); st.show(); return s; });
        for (var lane : List.of(UsageTabTest.MAIN, UsageTabTest.ZED)) {
            UsageTabTest.onFx(() -> { tab.start(); tab.select(lane); tab.paid.redraw(); tab.applyCss(); tab.layout(); return null; });
            System.out.println("LANE " + lane.id() + " paid.lane=" + (tab.paid.lane == null ? null : tab.paid.lane.id()) + " usages=" + UsageTabTest.onFx(() -> tab.paid.b().usages.keySet()) + " shown=" + UsageTabTest.onFx(() -> tab.paid.view.shown) + " active=" + tab.paid.active);
            Thread.sleep(300);
            ScreenshotsTest.save(tab, scene, Path.of(System.getProperty("screenshots")).resolve("usage-widget-" + lane.id() + ".png"));
        }
    }
}
