package ccsuite.ccacc;

import module java.base;
import ccsuite.base.model.CCAPICredential;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class OrgLaneEditsTest {

    final List<CCAPICredential> all = List.of(OrgLanesTest.acct("F1", "f", 0), OrgLanesTest.acct("Y1", "zed", 1), OrgLanesTest.acct("U1", "orga", 1), OrgLanesTest.acct("U2", "orga", 1));

    @Test void settingTheLauncherNameAndColourSticks() {
        var s = new CcaccSettings();
        OrgLaneEdits.set(s, all, "zed", "ZED", "#aa00ff", "yclaude", null, null);
        var l = OrgLanes.of(all, s).byId("zed").orElseThrow();
        assertEquals(List.of("ZED", "#aa00ff", "yclaude"), List.of(l.name(), l.color(), l.launcher()));
    }

    @Test void badInputChangesNothing() {
        var s = new CcaccSettings();
        assertThrows(IllegalArgumentException.class, () -> OrgLaneEdits.set(s, all, "zed", null, "purple", null, null, null));
        assertThrows(IllegalArgumentException.class, () -> OrgLaneEdits.set(s, all, "zed", null, null, "pclaude", null, null));
        assertThrows(IllegalArgumentException.class, () -> OrgLaneEdits.set(s, all, "zed", null, null, "claude", null, null));
        assertThrows(IllegalArgumentException.class, () -> OrgLaneEdits.set(s, all, "zed", null, null, "Y Claude", null, null));
        assertThrows(IllegalArgumentException.class, () -> OrgLaneEdits.set(s, all, "zed", null, null, null, "relative/dir", null));
        assertThrows(IllegalArgumentException.class, () -> OrgLaneEdits.set(s, all, "nosuch", "x", null, null, null, null));
        assertTrue(s.orgLanes().isEmpty(), "nothing was remembered by a refused edit");
    }

    @Test void aLauncherAnotherLaneHasIsRefused() {
        var s = new CcaccSettings();
        OrgLaneEdits.set(s, all, "zed", null, null, "yclaude", null, null);
        assertThrows(IllegalArgumentException.class, () -> OrgLaneEdits.set(s, all, "orga", null, null, "yclaude", null, null));
    }

    @Test void makingAnotherLaneMainKeepsEveryLanesOwnLauncherAndFolder() {
        var s = new CcaccSettings();
        OrgLanes.of(all, s).remember(s);
        OrgLaneEdits.makeMain(s, all, "zed");
        var lanes = OrgLanes.of(all, s);
        assertEquals("zed", lanes.main().orElseThrow().id());
        assertEquals("claude", lanes.byId("orga").orElseThrow().launcher());
        assertNull(lanes.byId("orga").orElseThrow().configDir(), "the plain claude folder stays with the lane that had it");
        assertNotNull(lanes.byId("zed").orElseThrow().configDir());
        assertThrows(IllegalArgumentException.class, () -> OrgLaneEdits.makeMain(s, all, "f"));
    }

    @Test void theFreeLaneTakesANameColourAndVisibilityOnly() {
        var s = new CcaccSettings();
        OrgLaneEdits.set(s, all, "free", "Free", "#00aa00", null, null, false);
        assertFalse(OrgLanes.of(all, s).byId("free").orElseThrow().show());
        assertThrows(IllegalArgumentException.class, () -> OrgLaneEdits.set(s, all, "free", null, null, "zclaude", null, null));
    }

    @Test void aLaneCanHaveItsOwnWatcherModeAndGoBackToTheGlobalOne() {
        var s = new CcaccSettings();
        OrgLaneEdits.mode(s, all, "zed", "Locked");
        assertEquals("locked", s.decl("zed").orElseThrow().mode());
        OrgLaneEdits.mode(s, all, "zed", "default");
        assertEquals("", s.decl("zed").orElseThrow().mode());
        assertThrows(IllegalArgumentException.class, () -> OrgLaneEdits.mode(s, all, "zed", "sleepy"));
        assertThrows(IllegalArgumentException.class, () -> OrgLaneEdits.mode(s, all, "free", "auto"));
    }
}
