package ccsuite.ccacc;

import module java.base;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import static org.junit.jupiter.api.Assertions.*;

class LaneLauncherTest {

    OrgLane lane(Path dir) { return new OrgLane("zed", false, "zed", "ZED", "#8e44ad", "yclaude", false, true, dir); }

    @Test void aThemeTakesTheLanesHueAndKeepsEachColoursLightness() {
        var out = LaneTheme.of("{\"name\": \"fclaude (green)\", \"claude\": \"#7bd88f\", \"dark\": \"#173d28\"}", "yclaude", "#8e44ad");
        assertTrue(out.contains("\"name\": \"yclaude\""), out);
        var h = LaneTheme.hsl("#8e44ad")[0];
        var c = LaneTheme.hsl(Pattern.compile("#[0-9a-f]{6}").matcher(out.substring(out.indexOf("\"claude\""))).results().findFirst().orElseThrow().group());
        assertEquals(h, c[0], 3.0);
        assertEquals(LaneTheme.hsl("#7bd88f")[2], c[2], 0.02);
    }

    @Test void theFolderIsPreparedFromTheNormalOneWithoutItsLogin(@TempDir Path tmp) throws Exception {
        var normal = tmp.resolve("normal");
        Files.createDirectories(normal.resolve("skills/s1"));
        Files.writeString(normal.resolve("CLAUDE.md"), "rules");
        Files.writeString(normal.resolve("proj.md"), "imported");
        Files.writeString(normal.resolve("skills/s1/SKILL.md"), "skill");
        Files.writeString(normal.resolve(".credentials.json"), "{\"secret\":1}");
        Files.writeString(normal.resolve("settings.json"), "{\"hooks\":{\"Stop\":[]},\"theme\":\"dark\"}");
        var dir = tmp.resolve("lane");
        LaneLauncher.prepare(lane(dir), normal);
        assertEquals("rules", Files.readString(dir.resolve("CLAUDE.md")));
        assertEquals("imported", Files.readString(dir.resolve("proj.md")));
        assertEquals("skill", Files.readString(dir.resolve("skills/s1/SKILL.md")));
        assertFalse(Files.exists(dir.resolve(".credentials.json")), "a login is never copied from another folder");
        var settings = Files.readString(dir.resolve("settings.json"));
        assertTrue(settings.contains("custom:yclaude") && settings.contains("hooks"), settings);
        assertTrue(Files.exists(dir.resolve("themes/yclaude.json")));
        assertTrue(Files.readString(dir.resolve(".claude.json")).contains("hasCompletedOnboarding"));
    }

    @Test void aSecondStartKeepsTheLanesOwnNewerFilesAndItsLogin(@TempDir Path tmp) throws Exception {
        var normal = tmp.resolve("normal");
        Files.createDirectories(normal);
        Files.writeString(normal.resolve("CLAUDE.md"), "v1");
        var dir = tmp.resolve("lane");
        LaneLauncher.prepare(lane(dir), normal);
        Files.writeString(dir.resolve(".credentials.json"), "{\"mine\":1}");
        LaneLauncher.prepare(lane(dir), normal);
        assertEquals("{\"mine\":1}", Files.readString(dir.resolve(".credentials.json")));
    }

    @Test void theEnvironmentNamesTheLanesFolder(@TempDir Path tmp) {
        assertEquals(tmp.toString(), LaneLauncher.env(lane(tmp)).get("CLAUDE_CONFIG_DIR"));
    }
}
