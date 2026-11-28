package ccsuite.ccacc;

import module java.base;

/**
 * {@code ccacc fclaude [claude arguments]}: Claude Code through the free lane (127.0.0.1:8686), the same job as {@code fclaude.bat} but a part of the one ccacc launcher, so it runs on
 * Windows and on macOS alike. Same {@code claude} and same configuration; only the endpoint, the model names, no MCP servers, one line in the system prompt and its green theme differ.
 * Unlike the .bat, the status line (a Windows-only bun script) is left out.
 */
final class Fclaude {

    static final String APPEND = "This is fclaude: Claude Code on a plan that does not support the Opus model.";

    /** The environment the free lane needs, on top of the caller's own. */
    static Map<String, String> env(int port, String compactTokens, String job) {
        var env = new LinkedHashMap<String, String>();
        env.put("ANTHROPIC_BASE_URL", "http://127.0.0.1:" + port);
        env.put("ANTHROPIC_AUTH_TOKEN", "ccacc-local");
        env.put("ANTHROPIC_MODEL", "claude-sonnet-5-5");
        env.put("ANTHROPIC_DEFAULT_SONNET_MODEL", "claude-sonnet-5-5");
        env.put("ANTHROPIC_DEFAULT_HAIKU_MODEL", "claude-haiku-5-5");
        env.put("ANTHROPIC_DEFAULT_OPUS_MODEL", "claude-sonnet-5-5");
        env.put("ANTHROPIC_SMALL_FAST_MODEL", "claude-haiku-5-5");
        env.put("CLAUDE_CODE_AUTO_COMPACT_WINDOW", compactTokens);
        if (job != null && !job.isBlank()) env.put("ANTHROPIC_CUSTOM_HEADERS", "x-ccacc-job: " + job);
        return env;
    }

    /** The compaction window from the lane's own limits ({@code compactTokens=N}); 425000 when it cannot say. */
    static String compactTokens(String limitLines) {
        return limitLines.lines().filter(l -> l.startsWith("compactTokens=")).map(l -> l.substring(14).trim()).filter(v -> v.matches("\\d+")).findFirst().orElse("425000");
    }

    static List<String> command(String claude, Path settings, Path mcp, List<String> rest) {
        var cmd = new ArrayList<>(List.of(claude, "--settings", settings.toString(), "--strict-mcp-config", "--mcp-config", mcp.toString(), "--append-system-prompt", APPEND));
        cmd.addAll(rest);
        return cmd;
    }

    /** The claude executable: on the PATH, else where its installer puts it (~/.local/bin is not on a non-login shell's PATH on a Mac). */
    static Optional<Path> findClaude(String path, Path home, boolean windows) {
        var names = windows ? List.of("claude.exe", "claude.cmd") : List.of("claude");
        var dirs = Stream.concat(Arrays.stream(path == null ? new String[0] : path.split(File.pathSeparator)).filter(d -> !d.isBlank()).map(Path::of), Stream.of(home.resolve(".local").resolve("bin")));
        return dirs.flatMap(d -> names.stream().map(d::resolve)).filter(Files::isRegularFile).findFirst();
    }

    static boolean laneUp(int port) {
        try {
            var http = java.net.http.HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(3)).build();
            http.send(java.net.http.HttpRequest.newBuilder(URI.create("http://127.0.0.1:" + port + "/v1/models")).timeout(Duration.ofSeconds(3)).build(), java.net.http.HttpResponse.BodyHandlers.discarding());
            return true;
        } catch (Exception e) {
            return false;
        }
    }

    static void extract(String resource, Path to, boolean overwrite) throws IOException {
        if (!overwrite && Files.exists(to)) return;
        Files.createDirectories(to.getParent());
        try (var in = Fclaude.class.getResourceAsStream("fclaude/" + resource)) { Files.write(to, in.readAllBytes()); }
    }

    static String limits() {
        var args = List.of("lanes", "limits");
        try {
            var reply = ControlClient.send(Control.defaultFile(), args).orElseGet(() -> new LaneCommands(new CcaccSettingsStore(), null).run(args));
            return reply.ok() ? reply.message() : "";
        } catch (Exception e) {
            return "";
        }
    }

    static int run(String[] rest) {
        var home = Path.of(System.getProperty("user.home"));
        var port = Optional.ofNullable(System.getenv("CCACC_FCLAUDE_PORT")).map(Integer::parseInt).orElse(8686);
        var claude = findClaude(System.getenv("PATH"), home, System.getProperty("os.name").startsWith("Windows"));
        if (claude.isEmpty()) { System.err.println("[ERROR] claude is not on the PATH (and not in ~/.local/bin)."); return 1; }
        if (!laneUp(port)) { System.err.println("[ERROR] nothing answers on 127.0.0.1:" + port + ": start ccacc and switch the lanes on with: ccacc lanes on."); return 1; }
        try {
            var dir = home.resolve("ccsuite").resolve("ccacc").resolve("fclaude");
            extract("theme.json", home.resolve(".claude").resolve("themes").resolve("fclaude.json"), false);
            extract("settings.json", dir.resolve("settings.json"), true);
            extract("mcp.json", dir.resolve("mcp.json"), true);
            var pb = new ProcessBuilder(command(claude.get().toString(), dir.resolve("settings.json"), dir.resolve("mcp.json"), List.of(rest))).inheritIO();
            pb.environment().putAll(env(port, compactTokens(limits()), System.getenv("CCACC_JOB")));
            return pb.start().waitFor();
        } catch (Exception e) {
            System.err.println("[ERROR] " + e.getMessage());
            return 1;
        }
    }

    private Fclaude() {}
}
