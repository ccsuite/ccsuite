package ccsuite.ccacc;

import module java.base;
import ccsuite.base.model.CCAPICredential;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import static org.junit.jupiter.api.Assertions.*;

class OrgLaneCommandsTest {

    final List<CCAPICredential> all = List.of(OrgLanesTest.acct("F1", "f", 0), OrgLanesTest.acct("Y1", "zed", 1), OrgLanesTest.acct("U1", "orga", 1), OrgLanesTest.acct("U2", "orga", 1));

    @Test void settingAndShowingThroughTheSettingsFile(@TempDir Path dir) {
        var store = new CcaccSettingsStore(dir.resolve("settings.json"));
        var c = new OrgLaneCommands(store, null, () -> all);
        assertTrue(c.run(List.of("lanes", "org", "set", "zed", "name=ZED", "launcher=yclaude", "color=#8e44ad")).ok());
        assertTrue(c.run(List.of("lanes", "org", "main", "yclaude")).ok());
        var s = store.load();
        assertEquals("zed", s.mainOrgId());
        var text = String.join("\n", OrgLaneCommands.lines(s, all));
        assertTrue(text.contains("yclaude") && text.contains("MAIN") && text.contains("ZED"), text);
    }

    @Test void aRefusedEditWritesNothing(@TempDir Path dir) {
        var store = new CcaccSettingsStore(dir.resolve("settings.json"));
        var c = new LaneCommands(store, null);
        var r = new OrgLaneCommands(store, null, () -> all);
        assertThrows(IllegalArgumentException.class, () -> r.run(List.of("lanes", "org", "set", "zed", "launcher=pclaude")));
        assertThrows(IllegalArgumentException.class, () -> r.run(List.of("lanes", "org", "main", "fclaude")));
        assertFalse(Files.exists(dir.resolve("settings.json")));
        assertNotNull(c);
    }
}
