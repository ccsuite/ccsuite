package ccsuite.ccacc;

import module java.base;
import ccsuite.base.model.CCAPICredential;

/**
 * Splits the accounts into lanes: ONE free lane (tier 0, every free account belongs to a different organisation) and one paid lane per organisation id. Order: free, the main paid
 * lane, then the other paid lanes in the order their first account appears. The main lane is the one the user declared ({@code mainOrgId}), else the organisation with most paid
 * accounts (the first one on a tie). A paid account with no org id counts with the main lane. A lane that is new gets a default name, colour, launcher ({@code claude} for main,
 * {@code p2claude}, {@code p3claude} ... for the others) and config dir, and {@link #remember} writes that into the settings so it stays the same afterwards.
 */
final class OrgLanes {

    static final List<String> PALETTE = List.of("#1e88e5", "#8e44ad", "#e67e22", "#16a085", "#c0392b", "#7f8c8d", "#d4ac0d", "#2c3e50");
    static final String FREE_COLOR = "#2e9d4f";
    /** In a declaration: this lane uses Claude Code's normal config dir (~/.claude, or CLAUDE_CONFIG_DIR), so plain `claude` is its launcher. Kept even if another lane is made main later. */
    static final String NORMAL_DIR = "~/.claude";

    final List<OrgLane> lanes;

    private OrgLanes(List<OrgLane> lanes) { this.lanes = lanes; }

    /** The paid org ids in order of first appearance (accounts with no org id are left out: they join the main lane). */
    static List<String> paidOrgs(List<CCAPICredential> all) {
        return all.stream().filter(c -> c.tier() >= 1).map(CCAPICredential::orgId).filter(o -> o != null && !o.isBlank()).distinct().toList();
    }

    /** The main org: the declared one when some paid account has it, else the org with most paid accounts. Null when there is no paid account with an org id. */
    static String mainOrg(List<CCAPICredential> all, String declared) {
        var orgs = paidOrgs(all);
        if (declared != null && orgs.contains(declared)) return declared;
        return orgs.stream().max(Comparator.comparingLong((String o) -> all.stream().filter(c -> c.tier() >= 1 && o.equals(c.orgId())).count()).thenComparing(o -> -orgs.indexOf(o))).orElse(null);
    }

    static OrgLanes of(List<CCAPICredential> all, CcaccSettings s) {
        var orgs = paidOrgs(all);
        var main = mainOrg(all, s.mainOrgId());
        var order = new ArrayList<String>();
        if (main != null) order.add(main);
        orgs.stream().filter(o -> !o.equals(main)).forEach(order::add);
        s.orgLanes().stream().map(OrgLaneDecl::orgId).filter(o -> !o.isBlank() && !order.contains(o)).forEach(order::add);   // a lane added by hand, before any account is in it
        var lanes = new ArrayList<OrgLane>();
        lanes.add(freeLane(s));
        var taken = order.stream().anyMatch(o -> s.decl(o).map(d -> d.configDir().equals(NORMAL_DIR)).orElse(false));   // a lane that was given the normal folder keeps it, even when another is made main later
        for (var i = 0; i < order.size(); i++) lanes.add(paidLane(order.get(i), i, order.get(i).equals(main), order.get(i).equals(main) && !taken, s));
        return new OrgLanes(List.copyOf(lanes));
    }

    static OrgLane freeLane(CcaccSettings s) {
        var d = s.freeLane();
        return new OrgLane(OrgLane.FREE_ID, true, null, or(d.name(), "Free"), or(d.color(), FREE_COLOR), or(d.launcher(), "fclaude"), false, d.show(), null);
    }

    static OrgLane paidLane(String org, int index, boolean main, boolean normalDir, CcaccSettings s) {
        var d = s.decl(org).orElseGet(() -> OrgLaneDecl.of(org));
        var launcher = or(d.launcher(), normalDir ? "claude" : "p" + (index + 1) + "claude");
        var dir = d.configDir().isBlank() ? (normalDir ? null : defaultDir(launcher)) : d.configDir().equals(NORMAL_DIR) ? null : Path.of(d.configDir());
        return new OrgLane(org, false, org, or(d.name(), main ? "Main" : launcher), or(d.color(), PALETTE.get(index % PALETTE.size())), launcher, main, d.show() && d.enabled(), dir);
    }

    /** Where a lane that is not the main one keeps Claude Code's config and its own login. */
    static Path defaultDir(String launcher) { return Path.of(System.getProperty("user.home"), "ccsuite", "ccacc", "lanes", launcher); }

    /** Writes the defaults of every lane that has no declaration yet into the settings; true when something was added. */
    boolean remember(CcaccSettings s) {
        var added = false;
        for (var l : lanes) {
            if (l.free() || s.decl(l.orgId()).isPresent()) continue;
            s.orgLanes().add(OrgLaneDecl.of(l.orgId()).name(l.name()).color(l.color()).launcher(l.launcher()).configDir(l.configDir() == null ? NORMAL_DIR : l.configDir().toString()));
            added = true;
        }
        return added;
    }

    Optional<OrgLane> byId(String id) { return lanes.stream().filter(l -> l.id().equals(id)).findFirst(); }

    Optional<OrgLane> main() { return lanes.stream().filter(OrgLane::main).findFirst(); }

    /** The paid lane that uses Claude Code's normal config folder (the one plain `claude` runs in), if any. */
    Optional<OrgLane> normal() { return lanes.stream().filter(l -> l.paid() && l.configDir() == null).findFirst(); }

    /** The lane an account belongs to: free for tier 0, its org's lane, the main lane when it has no org id. */
    OrgLane laneOf(CCAPICredential c) {
        if (c.tier() < 1) return lanes.getFirst();
        return lanes.stream().filter(l -> l.paid() && l.orgId().equals(c.orgId())).findFirst().or(this::main).orElse(lanes.getFirst());
    }

    List<CCAPICredential> accountsOf(OrgLane lane, List<CCAPICredential> all) { return all.stream().filter(c -> laneOf(c).id().equals(lane.id())).toList(); }

    private static String or(String v, String d) { return v == null || v.isBlank() ? d : v; }
}
