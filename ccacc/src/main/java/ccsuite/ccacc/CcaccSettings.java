package ccsuite.ccacc;

import ccsuite.oauthswap.watch.WatchMode;
import com.fasterxml.jackson.annotation.JsonAutoDetect;
import lombok.Data;
import lombok.experimental.Accessors;

/** Which parts run, and the watcher's mode; kept in {@code ~/ccsuite/ccacc/settings.json} and changed from the tray menu. */
@Data
@Accessors(fluent = true, chain = true)
@JsonAutoDetect(fieldVisibility = JsonAutoDetect.Visibility.ANY, getterVisibility = JsonAutoDetect.Visibility.NONE, isGetterVisibility = JsonAutoDetect.Visibility.NONE)
public class CcaccSettings {

    /** The account watcher (what {@code cswap watch} did). */
    boolean watch = true;
    /** The usage widget and taskbar card (what ccu did). */
    boolean widget = true;
    /** The local proxy (what ccls did); off until switched on. */
    boolean server = false;
    /** The gate (keys, grants, budgets, ledger) on 127.0.0.1:7787; off until switched on. */
    boolean gate = false;
    int gatePort = 7787;
    /** The outward link to the relay (phase 2): remote callers reach the gate through it; off until switched on. */
    boolean relay = false;
    int relayWorkers = 4;
    /** The three ports with modes (pclaude, fclaude, pfclaude) over the paid and the free lane, and the routing settings; off until switched on. */
    LaneSettings lanes = new LaneSettings();
    WatchMode watchMode = WatchMode.AUTO;
    /** The organisation id of the MAIN paid lane (the one plain {@code claude} uses); blank: the organisation with most paid accounts. Set in the Lanes tab. */
    String mainOrgId = "";
    /** What was declared or first chosen for each paid organisation lane (name, colour, launcher, config dir, shown), and for the free lane. */
    java.util.List<OrgLaneDecl> orgLanes = new java.util.ArrayList<>();
    OrgLaneDecl freeLane = new OrgLaneDecl();
    /** Where the launcher scripts (yclaude ...) are written; blank: next to ccacc on the PATH. */
    String launcherDir = "";
    /** The lane last chosen in the usage widget (its id: "free" or an organisation id); it opens there next time. */
    String lastLane = "";
    /** One usage widget for every lane (taskbar card and floating window, with the lane circles). Off: the old paid widget and the separate free window and card. Needs a restart. */
    boolean unifiedWidget = true;
    /** The floating usage window stays above other windows. Off by default: a window that is always on top is in the way. */
    boolean usageWindowOnTop = false;

    public java.util.Optional<OrgLaneDecl> decl(String orgId) { return orgLanes.stream().filter(d -> d.orgId().equals(orgId)).findFirst(); }
}
