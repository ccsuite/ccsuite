package ccsuite.ccacc;

import module java.base;
import ccsuite.accounts.*;
import com.fasterxml.jackson.databind.DeserializationFeature;
import com.fasterxml.jackson.databind.ObjectMapper;
import ccsuite.oauthswap.SwapService;

/**
 * PRP 39: a new login for one account WITHOUT touching Claude Code's own login, so running sessions are not disturbed. A terminal window runs {@code claude auth login} with
 * {@code CLAUDE_CONFIG_DIR} set to a folder of its own; ccacc waits for the login to land there, saves it as the account's snapshot (the same registration as the button on the
 * Accounts tab, which refuses a login of another e-mail), and deletes the folder, which held a live token. Replacing the live login of the account Claude Code is using is a separate,
 * confirmed step ({@link #applyLive}).
 */
final class LoginStart {

    private LoginStart() { }

    /** Opens the login terminal and starts waiting; {@code done} gets the outcome (a background thread). Returns the folder the login goes to. */
    static Path start(Core core, OrgLane lane, String id, String email, Consumer<String> done) throws IOException {
        var dir = Path.of(System.getProperty("user.home"), "ccsuite", "ccacc", "login", id + "-" + System.currentTimeMillis());
        Files.createDirectories(dir);
        launch(dir, id, email);
        Thread.ofVirtual().start(() -> done.accept(await(core, lane, dir, id)));
        return dir;
    }

    static void launch(Path dir, String id, String email) throws IOException {
        var cmd = "claude auth login" + (email != null && email.matches("[\\w.+@-]+") ? " --email " + email : "");
        var win = System.getProperty("os.name", "").toLowerCase().contains("win");
        ProcessBuilder pb;
        if (win) pb = new ProcessBuilder("cmd", "/c", "start", "ccacc login " + id, "cmd", "/k", cmd);
        else {
            var script = dir.resolve("login.command");
            Files.writeString(script, "#!/bin/sh\nexport CLAUDE_CONFIG_DIR='" + dir + "'\n" + cmd + "\necho; echo 'Done. You can close this window.'\n");
            script.toFile().setExecutable(true);
            pb = new ProcessBuilder(System.getProperty("os.name", "").toLowerCase().contains("mac") ? "open" : "x-terminal-emulator", script.toString());
        }
        pb.environment().put("CLAUDE_CONFIG_DIR", dir.toString());
        pb.start();
    }

    /** Waits up to ten minutes for the login file, then registers it for the account. */
    static String await(Core core, OrgLane lane, Path dir, String id) {
        try {
            var file = dir.resolve(".credentials.json");
            for (var i = 0; i < 300 && !Files.exists(file); i++) Thread.sleep(2000);
            if (!Files.exists(file)) return "No login arrived within ten minutes. Nothing was changed.";
            Thread.sleep(3000);   // Claude Code writes its identity block just after the token
            var mapper = new ObjectMapper().configure(DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES, false);
            var live = new ClaudeLiveStore(ClaudeCodePaths.forConfigDir(dir), mapper);
            var store = store(core, lane);
            var swap = new SwapService(live, store, view(core, lane), core.credentials.getCredentialsPath(), core.oauth);
            var c = swap.register(Optional.of(id));
            return "Saved the new login for " + c.id() + " (" + c.email() + ").";
        } catch (Exception e) {
            return "The new login was not saved: " + (e.getMessage() == null ? e : e.getMessage());
        } finally {
            deleteQuietly(dir);
        }
    }

    static AccountStore store(Core core, OrgLane lane) { return lane == null || core.laneCore(lane) == null ? core.store : core.laneCore(lane).store; }

    static ClaudeLiveStore live(Core core, OrgLane lane) { return lane == null || core.laneCore(lane) == null ? core.live : core.laneCore(lane).live; }

    static ccsuite.base.model.CCAPIsCredentials view(Core core, OrgLane lane) {
        return new LaneView(core.creds, core.settings::get, lane == null || lane.configDir() == null ? l -> l.paid() && l.configDir() == null : l -> l.id().equals(lane.id()));
    }

    /** Puts the saved login of the account Claude Code is on into Claude Code's own login place, so its sessions find it at the next token read. */
    static void applyLive(Core core, OrgLane lane, String id) throws IOException {
        var a = store(core, lane).load(id);
        var live = live(core, lane);
        live.writeCredentials(a.credentials());
        if (a.oauthAccount() != null) live.writeOauthAccount(a.oauthAccount());
    }

    static void deleteQuietly(Path dir) {
        try (var s = Files.walk(dir)) {
            s.sorted(Comparator.reverseOrder()).forEach(p -> p.toFile().delete());
        } catch (IOException e) {
            // a leftover folder in ~/ccsuite/ccacc/login is harmless once its token is dead or saved
        }
    }
}
