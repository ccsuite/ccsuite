package ccsuite.ccacc;

import module java.base;
import ccsuite.base.model.CCAPICredential;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import static org.junit.jupiter.api.Assertions.*;

class LaneScriptsTest {

    final List<CCAPICredential> all = List.of(OrgLanesTest.acct("U1", "orga", 1), OrgLanesTest.acct("U2", "orga", 1), OrgLanesTest.acct("Y1", "zed", 1));

    @Test void oneScriptPerLaneWithItsOwnFolderAndNeverOverOneThatIsNotOurs(@TempDir Path dir) throws Exception {
        var s = new CcaccSettings();
        OrgLaneEdits.set(s, all, "zed", null, null, "yclaude", null, null);
        var lanes = OrgLanes.of(all, s).lanes;
        Files.writeString(dir.resolve("p2claude.bat"), "someone else's");
        var said = LaneScripts.write(lanes, dir, true);
        assertEquals("@echo off\r\nREM " + LaneScripts.MARK + " (written by ccacc, rewritten when the lane changes)\r\nccacc lane yclaude %*\r\n", Files.readString(dir.resolve("yclaude.bat")));
        assertFalse(Files.exists(dir.resolve("claude.bat")), "the normal-folder lane and the free lane get none");
        assertEquals(3, said.size(), "fclaude and pclaude always, plus yclaude");
        assertEquals("someone else's", Files.readString(dir.resolve("p2claude.bat")), "a bystander file is not touched");
        Files.writeString(dir.resolve("yclaude.bat"), Files.readString(dir.resolve("yclaude.bat")));
        assertTrue(LaneScripts.write(lanes, dir, true).stream().anyMatch(l -> l.startsWith("wrote") && l.endsWith("yclaude.bat")), "our own file is rewritten");
        Files.writeString(dir.resolve("yclaude.bat"), "mine");
        assertTrue(LaneScripts.write(lanes, dir, true).stream().anyMatch(l -> l.contains("yclaude.bat exists") && l.contains("left alone")));
    }

    @Test void aRenamedLaunchersOldScriptIsRemovedOnlyWhenOurs(@TempDir Path dir) throws Exception {
        var lanes = OrgLanes.of(all, new CcaccSettings()).lanes;
        LaneScripts.write(lanes, dir, true);
        assertTrue(LaneScripts.retire(dir, "p2claude", true).startsWith("removed"));
        assertFalse(Files.exists(dir.resolve("p2claude.bat")));
        assertNull(LaneScripts.retire(dir, "p2claude", true), "nothing left to remove");
        Files.writeString(dir.resolve("old.bat"), "someone else's");
        assertNull(LaneScripts.retire(dir, "old", true));
        assertTrue(Files.exists(dir.resolve("old.bat")), "a file that is not ours stays");
    }

    @Test void aLaunchersShellFormOnAMac(@TempDir Path dir) throws Exception {
        var lanes = OrgLanes.of(all, new CcaccSettings()).lanes;
        LaneScripts.write(lanes, dir, false);
        assertTrue(Files.readString(dir.resolve("p2claude")).contains("exec ccacc lane p2claude \"$@\""));
    }

    @Test void theTwoFixedLanesGetLaunchersEvenWithNoOrganisationLane(@TempDir Path dir) throws Exception {
        LaneScripts.write(List.of(), dir, true);
        assertTrue(Files.readString(dir.resolve("fclaude.bat")).contains("ccacc fclaude %*"));
        assertTrue(Files.readString(dir.resolve("pclaude.bat")).contains("ccacc pclaude %*"));
        LaneScripts.write(List.of(), dir, false);
        assertTrue(Files.readString(dir.resolve("pclaude")).startsWith("#!/bin/sh"));
        assertTrue(Files.readString(dir.resolve("fclaude")).contains("exec ccacc fclaude \"$@\""));
    }
}
