package ccsuite.ccacc;

import module java.base;
import ccsuite.base.config.CredentialsManager;
import ccsuite.base.model.CCAPICredential;
import ccsuite.ccacc.Control.Reply;

/**
 * {@code ccacc lanes org}: list the lanes (free, the main paid lane, one per organisation), declare the main lane, and set a lane's name, colour, launcher, config folder and
 * visibility. The same edits the Org lanes tab makes ({@link OrgLaneEdits}). Inside the running app the live settings change and are saved; alone, the settings file.
 */
final class OrgLaneCommands {

    final CcaccSettingsStore store;
    final LaneHost host;
    final Supplier<List<CCAPICredential>> accounts;

    OrgLaneCommands(CcaccSettingsStore store, LaneHost host) { this(store, host, OrgLaneCommands::loadAccounts); }

    static List<CCAPICredential> loadAccounts() {
        try { return new CredentialsManager().load().credentials(); } catch (Exception e) { throw new IllegalArgumentException("cannot read the accounts: " + e.getMessage()); }
    }

    /** The accounts, or none when the file is not there yet. */
    static List<CCAPICredential> accountsOrNone(Supplier<List<CCAPICredential>> accounts) {
        try { return accounts.get(); } catch (IllegalArgumentException e) { return List.of(); }
    }

    OrgLaneCommands(CcaccSettingsStore store, LaneHost host, Supplier<List<CCAPICredential>> accounts) { this.store = store; this.host = host; this.accounts = accounts; }

    /** The running app, when there is one: lane changes reach its watchers and windows at once. */
    static volatile Parts live;

    static final String USAGE = "lanes org [show] | main <lane> | set <lane> name=<text> color=#rrggbb launcher=<name> dir=<full path|default> show=on|off | add <orgId> [name=..] | remove <lane> | enable|disable <lane> | mode <lane> auto|locked|paused|default | status | window ontop on|off | widget one|old | scripts [folder]   (a <lane> is its id, launcher or name)";

    Reply run(List<String> args) {   // args: lanes org ...
        var sub = args.size() > 2 ? args.get(2) : "show";
        var s = host != null ? host.settings : store.load();
        var all = sub.equals("scripts") ? accountsOrNone(accounts) : accounts.get();   // a new user has no accounts yet and still gets pclaude and fclaude
        var reply = switch (sub) {
            case "show", "list" -> Reply.ok(String.join("\n", lines(s, all)));
            case "main" -> { needs(args, 4); var l = find(s, all, args.get(3)); if (l.free()) throw new IllegalArgumentException("the free lane cannot be the main paid lane"); OrgLaneEdits.makeMain(s, all, l.id()); yield Reply.ok(l.launcher() + " is the main lane now"); }
            case "scripts" -> scripts(s, all, args.size() > 3 ? args.get(3) : null);
            case "mode" -> { needs(args, 5); var l = find(s, all, args.get(3)); OrgLaneEdits.mode(s, all, l.id(), args.get(4)); yield Reply.ok(l.launcher() + " watcher: " + (args.get(4).equals("default") ? "follows the global mode" : args.get(4))); }
            case "add" -> { needs(args, 4); OrgLaneEdits.addLane(s, all, args.get(3), args.subList(4, args.size()).stream().filter(p -> p.startsWith("name=")).map(p -> p.substring(5)).findFirst().orElse("")); yield Reply.ok("added a lane for " + args.get(3) + "; accounts join it by their organisation id (ccacc account set <id> orgId=" + args.get(3) + ")"); }
            case "remove" -> { needs(args, 4); var l = find(s, all, args.get(3)); OrgLaneEdits.removeLane(s, all, l.id()); yield Reply.ok("removed lane " + l.name()); }
            case "enable", "disable" -> { needs(args, 4); var l = find(s, all, args.get(3)); OrgLaneEdits.enable(s, all, l.id(), sub.equals("enable")); yield Reply.ok("lane " + l.name() + (sub.equals("enable") ? " is on" : " is switched off: hidden, no watcher, no token keeper; its accounts and logins are kept")); }
            case "status" -> Reply.ok(live == null ? "ccacc is not running: there is no watcher to report" : String.join("\n", live.laneStatusLines()));
            case "window" -> { needs(args, 5); if (!args.get(3).equals("ontop")) throw new IllegalArgumentException(USAGE); setOnTop(s, args.get(4).equals("on")); yield Reply.ok("the usage window is " + (args.get(4).equals("on") ? "kept above other windows" : "an ordinary window")); }
            case "widget" -> { needs(args, 4); s.unifiedWidget(args.get(3).equals("one")); yield Reply.ok(args.get(3).equals("one") ? "one widget for every lane, after the next start of ccacc" : "the old separate paid and free widgets, after the next start of ccacc"); }
            case "set" -> { needs(args, 5); yield set(s, all, find(s, all, args.get(3)), args.subList(4, args.size())); }
            default -> throw new IllegalArgumentException(USAGE);
        };
        if (!List.of("show", "list", "status").contains(sub)) {
            OrgLanes.of(all, s).remember(s);
            if (host != null) host.store.save(s); else store.save(s);
            var p = live;
            if (p != null) javafx.application.Platform.runLater(() -> { p.laneRunner.sync(); p.laneRunner.applyModes(); var w = p.laneWidget; if (w != null) w.window.tab.start(); });
        }
        return reply;
    }

    Reply set(CcaccSettings s, List<CCAPICredential> all, OrgLane lane, List<String> pairs) {
        String name = null, color = null, launcher = null, dir = null; Boolean show = null;
        for (var p : pairs) {
            var i = p.indexOf('=');
            if (i < 1) throw new IllegalArgumentException(USAGE);
            var k = p.substring(0, i); var v = p.substring(i + 1);
            switch (k) {
                case "name" -> name = v;
                case "color", "colour" -> color = v;
                case "launcher" -> launcher = v;
                case "dir" -> dir = v.equals("default") ? OrgLanes.NORMAL_DIR : v;
                case "show" -> show = v.equals("on") || v.equals("true");
                default -> throw new IllegalArgumentException("no setting " + k + ": " + USAGE);
            }
        }
        var was = lane.launcher();
        OrgLaneEdits.set(s, all, lane.id(), name, color, launcher, dir, show);
        var moved = lane.free() || lane.configDir() == null ? "" : renamed(s, all, was, launcher);
        return Reply.ok("saved " + lane.id() + (moved.isBlank() ? "" : "\n" + moved));
    }

    /** Writes the launcher scripts of the lanes into the given folder (remembered), else the remembered one, else next to ccacc. */
    Reply scripts(CcaccSettings s, List<CCAPICredential> all, String dir) {
        if (dir != null) s.launcherDir(dir);
        try { return Reply.ok(String.join("\n", writeScripts(s, all))); } catch (java.io.IOException e) { throw new IllegalArgumentException(e.getMessage()); }
    }

    static List<String> writeScripts(CcaccSettings s, List<CCAPICredential> all) throws java.io.IOException {
        var windows = System.getProperty("os.name").startsWith("Windows");
        var dir = s.launcherDir().isBlank() ? LaneScripts.defaultDir(System.getenv("PATH"), windows) : Path.of(s.launcherDir());
        var said = new ArrayList<>(LaneScripts.write(OrgLanes.of(all, s).lanes, dir, windows));
        said.add(LanePath.ensure(dir, System.getenv("PATH"), windows, Path.of(System.getProperty("user.home"))));
        return said;
    }

    /** At every start of the app (and after install): the launchers exist and their folder is on the PATH. Quiet unless something is wrong; never stops the app. */
    static void ensureScripts(CcaccSettings s, List<CCAPICredential> all) {
        try { writeScripts(s, all).stream().filter(l -> l.contains("left alone") || l.contains("could not")).forEach(l -> System.err.println("ccacc: " + l)); }
        catch (Exception e) { System.err.println("ccacc: launcher scripts not written: " + e); }
    }

    /** After a launcher was renamed: removes the old script when it is one of ours, and writes the new one. Returns what was done, or a note when it could not. */
    static String renamed(CcaccSettings s, List<CCAPICredential> all, String oldLauncher, String newLauncher) {
        if (oldLauncher == null || oldLauncher.equals(newLauncher)) return "";
        try {
            var windows = System.getProperty("os.name").startsWith("Windows");
            var dir = s.launcherDir().isBlank() ? LaneScripts.defaultDir(System.getenv("PATH"), windows) : Path.of(s.launcherDir());
            var old = LaneScripts.retire(dir, oldLauncher, windows);
            return String.join("; ", old == null ? List.<String>of() : List.of(old)) + (old == null ? "" : "; ") + String.join("; ", writeScripts(s, all));
        } catch (java.io.IOException e) {
            return "launcher scripts not updated: " + e.getMessage();
        }
    }

    void setOnTop(CcaccSettings s, boolean on) {
        s.usageWindowOnTop(on);
        var p = live;
        if (p != null) javafx.application.Platform.runLater(() -> { if (p.laneWidget != null) p.laneWidget.window.onTop(on); });
    }

    static void needs(List<String> a, int n) { if (a.size() < n) throw new IllegalArgumentException(USAGE); }

    static OrgLane find(CcaccSettings s, List<CCAPICredential> all, String ref) {
        return OrgLanes.of(all, s).lanes.stream().filter(l -> l.id().equals(ref) || l.launcher().equals(ref) || l.name().equalsIgnoreCase(ref)).findFirst()
                .orElseThrow(() -> new IllegalArgumentException("no lane " + ref + " (lanes org shows them)"));
    }

    static List<String> lines(CcaccSettings s, List<CCAPICredential> all) {
        var lanes = OrgLanes.of(all, s);
        return lanes.lanes.stream().map(l -> "%-9s %-10s %s %-8s %d accounts%s%s".formatted(l.launcher(), l.name(), l.color(), l.free() ? "free" : l.main() ? "MAIN" : "paid",
                lanes.accountsOf(l, all).size(), l.free() ? "" : "  org " + l.shortOrg() + "  dir " + (l.configDir() == null ? "~/.claude" : l.configDir()), l.show() ? "" : "  (hidden)")).toList();
    }
}
