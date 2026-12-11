package ccsuite.ccacc;

import module java.base;
import com.fasterxml.jackson.databind.node.ObjectNode;

/**
 * {@code ccacc lane <launcher> [claude arguments]}, what {@code yclaude}, {@code p2claude} ... run: Claude Code with {@code CLAUDE_CONFIG_DIR} set to the lane's own folder, so its
 * login, sessions and history are the lane's and never touch another organisation's. Each start first makes sure the folder holds what a fresh one would lack: the user's CLAUDE.md
 * and the documents it imports, settings (with the lane's theme), skills, commands, agents and hooks are copied in from the normal folder when newer, a theme in the lane's colour is written,
 * and the first-run screens are marked done. The lane's account is logged in by ccacc ({@link LaneKeeper}); the first time, log in inside the launcher with /login if ccacc has not.
 */
final class LaneLauncher {

    static final List<String> SHARED_DIRS = List.of("skills", "commands", "agents", "hooks");

    /** Makes the lane's folder ready; {@code normal} is Claude Code's normal folder to copy from. Safe to run on every start. */
    static void prepare(OrgLane lane, Path normal) throws IOException {
        var dir = lane.configDir();
        Files.createDirectories(dir.resolve("themes"));
        if (!normal.equals(dir) && Files.isDirectory(normal)) {
            try (var s = Files.list(normal)) { for (var f : s.filter(Files::isRegularFile).filter(f -> f.getFileName().toString().endsWith(".md") || f.getFileName().toString().equals("keybindings.json")).toList()) copyIfNewer(f, dir.resolve(f.getFileName())); }
            for (var d : SHARED_DIRS) if (Files.isDirectory(normal.resolve(d))) copyTree(normal.resolve(d), dir.resolve(d));
        }
        try (var in = LaneLauncher.class.getResourceAsStream("fclaude/theme.json")) {
            Files.writeString(dir.resolve("themes").resolve(lane.launcher() + ".json"), LaneTheme.of(new String(in.readAllBytes()), lane.launcher(), lane.color()));
        }
        var settings = Files.exists(normal.resolve("settings.json")) && !normal.equals(dir) ? (ObjectNode) CcaccSettingsStore.JSON.readTree(normal.resolve("settings.json").toFile()) : CcaccSettingsStore.JSON.createObjectNode();
        settings.put("theme", "custom:" + lane.launcher());
        CcaccSettingsStore.JSON.writeValue(dir.resolve("settings.json").toFile(), settings);
        var global = dir.resolve(".claude.json");
        var g = Files.exists(global) ? (ObjectNode) CcaccSettingsStore.JSON.readTree(global.toFile()) : CcaccSettingsStore.JSON.createObjectNode();
        if (!g.path("hasCompletedOnboarding").asBoolean()) { g.put("hasCompletedOnboarding", true); CcaccSettingsStore.JSON.writeValue(global.toFile(), g); }
    }

    static void copyIfNewer(Path from, Path to) throws IOException {
        if (Files.exists(to) && Files.getLastModifiedTime(to).compareTo(Files.getLastModifiedTime(from)) >= 0) return;
        Files.createDirectories(to.getParent());
        Files.copy(from, to, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.COPY_ATTRIBUTES);
    }

    static void copyTree(Path from, Path to) throws IOException {
        try (var w = Files.walk(from)) { for (var f : w.filter(Files::isRegularFile).toList()) copyIfNewer(f, to.resolve(from.relativize(f).toString())); }
    }

    static Map<String, String> env(OrgLane lane) { return Map.of("CLAUDE_CONFIG_DIR", lane.configDir().toString(), "CCACC_LANE", lane.launcher()); }

    static int run(String[] rest) {
        if (rest.length == 0) { System.err.println("ccacc lane <launcher> [claude arguments]"); return 1; }
        try {
            var s = new CcaccSettingsStore().load();
            var lane = OrgLaneCommands.find(s, OrgLaneCommands.loadAccounts(), rest[0]);
            if (lane.free()) { System.err.println("[ERROR] " + rest[0] + " is the free lane: use fclaude."); return 1; }
            var home = Path.of(System.getProperty("user.home"));
            var claude = Fclaude.findClaude(System.getenv("PATH"), home, System.getProperty("os.name").startsWith("Windows"));
            if (claude.isEmpty()) { System.err.println("[ERROR] claude is not on the PATH (and not in ~/.local/bin)."); return 1; }
            var args = new ArrayList<String>(List.of(claude.get().toString()));
            args.addAll(List.of(rest).subList(1, rest.length));
            var pb = new ProcessBuilder(args).inheritIO();
            if (lane.configDir() != null) { prepare(lane, home.resolve(".claude")); pb.environment().putAll(env(lane)); }
            return pb.start().waitFor();
        } catch (Exception e) {
            System.err.println("[ERROR] " + e.getMessage());
            return 1;
        }
    }

    private LaneLauncher() {}
}
