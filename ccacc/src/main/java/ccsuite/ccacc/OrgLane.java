package ccsuite.ccacc;

import java.nio.file.Path;

/**
 * One lane: the free lane (one, always), or a paid lane of one organisation. {@code id} is "free" or the org id. {@code configDir} is Claude Code's config directory for the lane,
 * or null for the main paid lane, which is the normal ~/.claude (so it works exactly as before). {@code storeRoot} is where the lane keeps its account snapshots.
 */
record OrgLane(String id, boolean free, String orgId, String name, String color, String launcher, boolean main, boolean show, Path configDir) {

    static final String FREE_ID = "free";

    boolean paid() { return !free; }

    /** The first characters of the org id, for a label where the name is not wanted. */
    String shortOrg() { return orgId == null ? "" : orgId.substring(0, Math.min(8, orgId.length())); }
}
