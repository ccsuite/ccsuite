package ccsuite.ccacc;

import module java.base;
import ccsuite.base.model.CCAPICredential;

/**
 * The changes the Org lanes tab and `ccacc lanes org ...` make to the lane declarations. Every one validates first and throws IllegalArgumentException with a sentence the user can act on;
 * nothing is changed when it throws. The main lane flag only says which lane is the default (first in the widget, takes accounts with no org id); a lane keeps its own launcher and config dir.
 */
final class OrgLaneEdits {

    static final Set<String> RESERVED = Set.of("pclaude", "pfclaude", "fclaude", "claude");

    static void makeMain(CcaccSettings s, List<CCAPICredential> all, String orgId) {
        if (!OrgLanes.paidOrgs(all).contains(orgId)) throw new IllegalArgumentException("no paid account has the organisation id " + orgId);
        s.mainOrgId(orgId);
    }

    /** Sets what is given (null leaves a field as it is); a blank value goes back to the default. */
    static void set(CcaccSettings s, List<CCAPICredential> all, String laneId, String name, String color, String launcher, String configDir, Boolean show) {
        var lanes = OrgLanes.of(all, s);
        var lane = lanes.byId(laneId).orElseThrow(() -> new IllegalArgumentException("no lane " + laneId));
        if (color != null && !color.isBlank() && !color.matches("#[0-9a-fA-F]{6}")) throw new IllegalArgumentException("a colour is written #rrggbb, like #8e44ad");
        if (launcher != null && !launcher.isBlank()) {
            if (!launcher.matches("[a-z][a-z0-9_-]{1,30}")) throw new IllegalArgumentException("a launcher name is lower case letters, digits, - or _, like yclaude");
            if (lane.free() ? !launcher.equals("fclaude") : RESERVED.contains(launcher) && !launcher.equals(lane.launcher()))
                throw new IllegalArgumentException(launcher + " is taken by another launcher (claude, fclaude, pclaude and pfclaude are reserved)");
            if (lanes.lanes.stream().anyMatch(l -> !l.id().equals(laneId) && l.launcher().equals(launcher))) throw new IllegalArgumentException("another lane already uses the launcher " + launcher);
        }
        if (configDir != null && !configDir.isBlank() && !configDir.equals(OrgLanes.NORMAL_DIR) && !Path.of(configDir).isAbsolute()) throw new IllegalArgumentException("the config folder is a full path");
        if (lane.free() && (configDir != null && !configDir.isBlank())) throw new IllegalArgumentException("the free lane has no config folder of its own");
        lanes.remember(s);
        var d = lane.free() ? s.freeLane() : s.decl(laneId).orElseThrow();
        if (name != null) d.name(name.strip());
        if (color != null) d.color(color.strip());
        if (launcher != null && !lane.free()) d.launcher(launcher.strip());
        if (configDir != null && !lane.free()) d.configDir(configDir.strip());
        if (show != null) d.show(show);
    }

    /** Adds a paid lane for an organisation id before any account is in it (accounts join it by that id: Manage tab, or ccacc account set <id> orgId=...). */
    static void addLane(CcaccSettings s, List<CCAPICredential> all, String orgId, String name) {
        var org = orgId == null ? "" : orgId.strip();
        if (org.isEmpty() || org.matches(".*\\s.*")) throw new IllegalArgumentException("the organisation id is needed, with no spaces");
        if (OrgLanes.of(all, s).byId(org).isPresent()) throw new IllegalArgumentException("there is already a lane for " + org);
        s.orgLanes().add(OrgLaneDecl.of(org).name(name == null ? "" : name.strip()));
        OrgLanes.of(all, s).remember(s);
    }

    /** Removes a lane that has no account. A lane with accounts is switched off instead ({@link #enable}) or its accounts are moved to another organisation first. */
    static void removeLane(CcaccSettings s, List<CCAPICredential> all, String laneId) {
        var lanes = OrgLanes.of(all, s);
        var lane = lanes.byId(laneId).orElseThrow(() -> new IllegalArgumentException("no lane " + laneId));
        if (lane.free()) throw new IllegalArgumentException("the free lane is always there: hide it instead");
        var n = lanes.accountsOf(lane, all).size();
        if (n > 0) throw new IllegalArgumentException("lane " + lane.name() + " has " + n + " account(s): move them to another organisation id (Manage tab) first, or switch the lane off");
        s.orgLanes().removeIf(d -> d.orgId().equals(laneId));
        if (laneId.equals(s.mainOrgId())) s.mainOrgId("");
        if (laneId.equals(s.lastLane())) s.lastLane("");
    }

    /** Switches a paid lane on or off. Off: hidden, no watcher, no token keeper; accounts and logins are kept. The lane that owns Claude Code's own folder cannot be switched off (hide it instead). */
    static void enable(CcaccSettings s, List<CCAPICredential> all, String laneId, boolean on) {
        var lanes = OrgLanes.of(all, s);
        var lane = lanes.byId(laneId).orElseThrow(() -> new IllegalArgumentException("no lane " + laneId));
        if (lane.free()) throw new IllegalArgumentException("the free lane is hidden or shown, not switched off");
        if (!on && lane.configDir() == null) throw new IllegalArgumentException("lane " + lane.name() + " is Claude Code's own folder: hide it instead of switching it off");
        lanes.remember(s);
        s.decl(laneId).orElseThrow().enabled(on);
    }

    /** Gives a paid lane its own watcher mode ("auto", "locked", "paused"), or "default" / blank to follow the global mode again. */
    static void mode(CcaccSettings s, List<CCAPICredential> all, String laneId, String mode) {
        var lanes = OrgLanes.of(all, s);
        var lane = lanes.byId(laneId).orElseThrow(() -> new IllegalArgumentException("no lane " + laneId));
        if (lane.free()) throw new IllegalArgumentException("the free lane has no account watcher");
        if (lane.configDir() == null) throw new IllegalArgumentException("lane " + lane.name() + " is Claude Code's own folder: its watcher follows the global mode");
        var m = mode == null || mode.isBlank() || mode.equals("default") ? "" : mode.toLowerCase(java.util.Locale.ROOT);
        if (!m.isEmpty() && !List.of("auto", "locked", "paused").contains(m)) throw new IllegalArgumentException("mode is auto, locked, paused or default");
        lanes.remember(s);
        s.decl(laneId).orElseThrow().mode(m);
    }

    private OrgLaneEdits() {}
}
