package ccsuite.ccacc;

import module java.base;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import static org.junit.jupiter.api.Assertions.*;

/** The folder of the launchers on the PATH, and `ccacc pclaude`'s environment. Neutral fixtures. */
class LanePathTest {

    @Test void windowsPathMatchIgnoresCaseAndTrailingSlash() {
        assertTrue(LanePath.contains("C:\\a;C:\\Tools\\Bin\\;C:\\z", Path.of("c:\\tools\\bin"), true));
        assertFalse(LanePath.contains("C:\\a;C:\\z", Path.of("C:\\tools\\bin"), true));
        assertFalse(LanePath.contains(null, Path.of("C:\\x"), true));
    }

    @Test void aProfileLineIsAddedOnceAndNeverRepeated(@TempDir Path home) throws Exception {
        var dir = home.resolve("ccsuite").resolve("bin");
        assertTrue(LanePath.ensure(dir, "/usr/bin", false, home).startsWith("added"));
        var profile = Files.readString(home.resolve(".profile"));
        assertTrue(profile.contains("export PATH=\"" + dir + ":$PATH\""));
        assertTrue(LanePath.ensure(dir, "/usr/bin", false, home).contains("already in"));
        assertEquals(profile, Files.readString(home.resolve(".profile")));
        assertTrue(LanePath.ensure(dir, dir.toString(), false, home).contains("is on the PATH"), "already on the PATH: nothing to do");
    }

    @Test void pclaudePointsAtThePaidLaneAndKeepsTheModelNames() {
        var env = Pclaude.env(8681, null);
        assertEquals("http://127.0.0.1:8681", env.get("ANTHROPIC_BASE_URL"));
        assertEquals(2, env.size(), "no model remapping on the paid lane");
        assertEquals("x-ccacc-job: j1", Pclaude.env(8681, "j1").get("ANTHROPIC_CUSTOM_HEADERS"));
    }
}
