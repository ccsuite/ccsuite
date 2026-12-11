package ccsuite.usagetracker.taskbar;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class LaneStripGeometryTest {

    @Test void theCirclesAreCentredAndEvenlySpaced() {
        var h = 47.0;
        var mid = LaneStripGeometry.centre(1, 3, h);
        assertEquals(h / 2, mid, 1e-9);
        assertEquals(LaneStripGeometry.pitch(3, h), LaneStripGeometry.centre(2, 3, h) - mid, 1e-9);
        assertTrue(LaneStripGeometry.centre(0, 3, h) - LaneStripGeometry.radius(3, h) >= 0, "the top circle is inside the card");
        assertTrue(LaneStripGeometry.centre(2, 3, h) + LaneStripGeometry.radius(3, h) <= h, "and so is the bottom one");
    }

    @Test void aPressLandsOnTheCircleItIsOverAndNowhereElse() {
        var h = 47.0;
        for (var i = 0; i < 3; i++) assertEquals(i, LaneStripGeometry.at(5, LaneStripGeometry.centre(i, 3, h), 3, h));
        assertEquals(-1, LaneStripGeometry.at(LaneStripGeometry.WIDTH + 1, h / 2, 3, h), "right of the strip is the card");
        assertEquals(-1, LaneStripGeometry.at(5, h / 2, 1, h), "one lane has no strip");
        assertEquals(-1, LaneStripGeometry.at(5, -3, 3, h));
    }

    @Test void theStripMakesRoomAndOnlyWithTwoOrMoreLanes() {
        var v = new CardView();
        assertEquals(0, v.laneOffset());
        v.lanes(java.util.List.of(new LaneDot("a", "A", "#1e88e5")), "a");
        assertEquals(0, v.laneOffset(), "one lane: no strip");
        v.lanes(java.util.List.of(new LaneDot("a", "A", "#1e88e5"), new LaneDot("b", "B", "#8e44ad")), "a");
        assertEquals(LaneStripGeometry.WIDTH, v.laneOffset());
        assertTrue(v.laneAt(4, 47.0 / 2 - LaneStripGeometry.pitch(2, 47) / 2, 47) >= 0);
    }
}
