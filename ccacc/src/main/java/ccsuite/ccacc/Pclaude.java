package ccsuite.ccacc;

import module java.base;

/**
 * {@code ccacc pclaude [claude arguments]}: Claude Code through the paid lane (127.0.0.1:8681), the same job as {@code pclaude.bat} but a part of the one ccacc launcher, so it runs on
 * Windows, macOS and Linux alike. Same {@code claude} and same configuration as plain {@code claude}; only the endpoint differs.
 */
final class Pclaude {

    /** The environment the paid lane needs, on top of the caller's own. */
    static Map<String, String> env(int port, String job) {
        var env = new LinkedHashMap<String, String>();
        env.put("ANTHROPIC_BASE_URL", "http://127.0.0.1:" + port);
        env.put("ANTHROPIC_AUTH_TOKEN", "ccacc-local");
        if (job != null && !job.isBlank()) env.put("ANTHROPIC_CUSTOM_HEADERS", "x-ccacc-job: " + job);
        return env;
    }

    static int run(String[] rest) {
        var port = Optional.ofNullable(System.getenv("CCACC_PCLAUDE_PORT")).map(Integer::parseInt).orElse(8681);
        return run(rest, port, Path.of(System.getProperty("user.home")), System.getenv("PATH"), System.getenv("CCACC_JOB"));
    }

    static int run(String[] rest, int port, Path home, String path, String job) {
        var claude = Fclaude.findClaude(path, home, System.getProperty("os.name").startsWith("Windows"));
        if (claude.isEmpty()) { System.err.println("[ERROR] claude is not on the PATH (and not in ~/.local/bin)."); return 1; }
        if (!Fclaude.laneUp(port)) { System.err.println("[ERROR] nothing answers on 127.0.0.1:" + port + ": start ccacc and switch the lanes on with: ccacc lanes on."); return 1; }
        try {
            var pb = new ProcessBuilder(Stream.concat(Stream.of(claude.get().toString()), Stream.of(rest)).toList()).inheritIO();
            pb.environment().putAll(env(port, job));
            return pb.start().waitFor();
        } catch (Exception e) {
            System.err.println("[ERROR] " + e.getMessage());
            return 1;
        }
    }

    private Pclaude() {}
}
