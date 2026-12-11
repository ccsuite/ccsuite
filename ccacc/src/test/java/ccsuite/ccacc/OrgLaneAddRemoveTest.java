package ccsuite.ccacc;

import module java.base;
import ccsuite.base.model.CCAPICredential;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import static org.junit.jupiter.api.Assertions.*;

class OrgLaneAddRemoveTest {

    final List<CCAPICredential> all = List.of(OrgLanesTest.acct("U1", "orga", 1), OrgLanesTest.acct("Y1", "zed", 1));

    @Test void aLaneAddedByHandAppearsBeforeAnyAccountIsInItAndCanBeRemoved() {
        var s = new CcaccSettings();
        OrgLaneEdits.addLane(s, all, "new-org", "Emergency");
        var lane = OrgLanes.of(all, s).byId("new-org").orElseThrow();
        assertEquals("Emergency", lane.name());
        assertTrue(lane.launcher().endsWith("claude"));
        assertThrows(IllegalArgumentException.class, () -> OrgLaneEdits.addLane(s, all, "new-org", "again"));
        assertThrows(IllegalArgumentException.class, () -> OrgLaneEdits.addLane(s, all, "has space", ""));
        OrgLaneEdits.removeLane(s, all, "new-org");
        assertTrue(OrgLanes.of(all, s).byId("new-org").isEmpty());
    }

    @Test void aLaneWithAccountsIsNotRemovedButCanBeSwitchedOff() {
        var s = new CcaccSettings();
        assertThrows(IllegalArgumentException.class, () -> OrgLaneEdits.removeLane(s, all, "zed"));
        assertThrows(IllegalArgumentException.class, () -> OrgLaneEdits.removeLane(s, all, "free"));
        OrgLaneEdits.enable(s, all, "zed", false);
        var zed = OrgLanes.of(all, s).byId("zed").orElseThrow();
        assertFalse(zed.show(), "a lane that is off is not offered");
        assertEquals(1, OrgLanes.of(all, s).accountsOf(zed, all).size(), "its account stays in it");
        OrgLaneEdits.enable(s, all, "zed", true);
        assertTrue(OrgLanes.of(all, s).byId("zed").orElseThrow().show());
    }

    @Test void theLaneInClaudeCodesOwnFolderCannotBeSwitchedOff() {
        var s = new CcaccSettings();
        assertThrows(IllegalArgumentException.class, () -> OrgLaneEdits.enable(s, all, "orga", false));
    }

    @Test void theCommandsDoTheSame(@TempDir Path dir) {
        var store = new CcaccSettingsStore(dir.resolve("settings.json"));
        var c = new OrgLaneCommands(store, null, () -> all);
        assertTrue(c.run(List.of("lanes", "org", "add", "o2", "name=Spare")).ok());
        assertTrue(c.run(List.of("lanes", "org", "disable", "zed")).ok());
        assertTrue(c.run(List.of("lanes", "org", "window", "ontop", "on")).ok());
        assertTrue(store.load().usageWindowOnTop());
        assertTrue(c.run(List.of("lanes", "org", "remove", "Spare")).ok());
        assertThrows(IllegalArgumentException.class, () -> c.run(List.of("lanes", "org", "remove", "zed")));
        assertTrue(String.join("\n", OrgLaneCommands.lines(store.load(), all)).contains("(hidden)"));
    }
}
