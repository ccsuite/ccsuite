package ccsuite.ccacc;

import module java.base;
import org.junit.jupiter.api.*;
import org.junit.jupiter.api.io.TempDir;

import static org.junit.jupiter.api.Assertions.*;

/** `ccacc fclaude`: what it sets, how it builds the claude command line and where it finds claude. Neutral fixtures. */
class FclaudeTest {

    @Test void envPointsAtTheLaneAndMapsOpusToSonnet() {
        var env = Fclaude.env(8686, "425000", null);
        assertEquals("http://127.0.0.1:8686", env.get("ANTHROPIC_BASE_URL"));
        assertEquals("claude-sonnet-5-5", env.get("ANTHROPIC_DEFAULT_OPUS_MODEL"));
        assertEquals("425000", env.get("CLAUDE_CODE_AUTO_COMPACT_WINDOW"));
        assertFalse(env.containsKey("ANTHROPIC_CUSTOM_HEADERS"));
        assertEquals("x-ccacc-job: j1", Fclaude.env(8686, "1", "j1").get("ANTHROPIC_CUSTOM_HEADERS"));
    }

    @Test void compactTokensComeFromTheLimitsOrFallBack() {
        assertEquals("380000", Fclaude.compactTokens("hard=340000\ncompactTokens=380000\n"));
        assertEquals("425000", Fclaude.compactTokens(""));
        assertEquals("425000", Fclaude.compactTokens("compactTokens=abc"));
    }

    @Test void commandKeepsTheUsersArgumentsLast() {
        var cmd = Fclaude.command("claude", Path.of("s.json"), Path.of("m.json"), List.of("--model", "haiku"));
        assertEquals(List.of("--model", "haiku"), cmd.subList(cmd.size() - 2, cmd.size()));
        assertTrue(cmd.contains("--strict-mcp-config"));
    }

    @Test void findsClaudeInTheInstallersFolderWhenNotOnThePath(@TempDir Path home) throws IOException {
        var bin = Files.createDirectories(home.resolve(".local").resolve("bin"));
        assertTrue(Fclaude.findClaude("/nowhere", home, false).isEmpty());
        var claude = Files.writeString(bin.resolve("claude"), "x");
        assertEquals(claude, Fclaude.findClaude("/nowhere", home, false).orElseThrow());
    }

    @Test void theBundledFilesAreThere() throws IOException {
        for (var name : List.of("theme.json", "settings.json", "mcp.json")) try (var in = Fclaude.class.getResourceAsStream("fclaude/" + name)) { assertNotNull(in, name); }
    }
}
