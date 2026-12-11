package ccsuite.ccacc;

import module java.base;
import com.sun.net.httpserver.HttpServer;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import static org.junit.jupiter.api.Assertions.*;

/** `ccacc pclaude` really starts claude with the lane's environment and the user's arguments, and refuses with a plain message when the lane is down or claude is missing. A fake claude and a fake lane. */
class PclaudeRunTest {

    static HttpServer lane() throws IOException {
        var s = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        s.createContext("/v1/models", x -> { x.sendResponseHeaders(200, -1); x.close(); });
        s.start();
        return s;
    }

    /** A claude that writes its environment variable and arguments into a file, as claude.cmd on Windows or an executable script elsewhere. */
    static Path fakeClaude(Path home, Path out) throws IOException {
        var bin = Files.createDirectories(home.resolve(".local").resolve("bin"));
        var windows = System.getProperty("os.name").startsWith("Windows");
        var f = bin.resolve(windows ? "claude.cmd" : "claude");
        Files.writeString(f, windows ? "@echo off\r\necho %ANTHROPIC_BASE_URL% %ANTHROPIC_AUTH_TOKEN% %* > \"" + out + "\"\r\n"
                : "#!/bin/sh\necho \"$ANTHROPIC_BASE_URL $ANTHROPIC_AUTH_TOKEN $*\" > \"" + out + "\"\n");
        f.toFile().setExecutable(true);
        return f;
    }

    @Test void startsClaudeOnThePaidLaneWithTheUsersArguments(@org.junit.jupiter.api.io.TempDir Path home) throws Exception {
        var out = home.resolve("seen.txt");
        fakeClaude(home, out);
        var server = lane();
        try {
            var port = server.getAddress().getPort();
            assertEquals(0, Pclaude.run(new String[]{"--model", "opus"}, port, home, "", null));
            assertEquals("http://127.0.0.1:" + port + " ccacc-local --model opus", Files.readString(out).strip());
        } finally { server.stop(0); }
    }

    @Test void saysWhatToDoWhenTheLaneIsDownOrClaudeIsMissing(@TempDir Path home) throws Exception {
        assertEquals(1, Pclaude.run(new String[0], 1, home, "", null), "no claude");
        fakeClaude(home, home.resolve("x.txt"));
        assertEquals(1, Pclaude.run(new String[0], 1, home, "", null), "nothing on the port");
        assertFalse(Files.exists(home.resolve("x.txt")), "claude was not started");
    }
}
