package ccsuite.ccacc;

import module java.base;
import ccsuite.accounts.*;
import ccsuite.oauthclient.InferenceProbeUsageClient;
import ccsuite.oauthswap.SwapService;
import ccsuite.oauthswap.usage.UsageService;
import com.fasterxml.jackson.databind.DeserializationFeature;
import com.fasterxml.jackson.databind.ObjectMapper;

/**
 * What one paid lane that is NOT in Claude Code's normal folder needs of its own: the login folder ({@code CLAUDE_CONFIG_DIR} of its launcher), its own account snapshots (so its tokens
 * are kept apart from every other lane's), a switcher and a usage service over only its accounts. The lane in the normal folder keeps using {@link Core}'s own.
 */
final class LaneCore {

    final OrgLane lane;
    final ClaudeLiveStore live;
    final AccountStore store;
    final SwapService swap;
    final UsageService usage;

    LaneCore(OrgLane lane, ClaudeLiveStore live, AccountStore store, SwapService swap, UsageService usage) { this.lane = lane; this.live = live; this.store = store; this.swap = swap; this.usage = usage; }

    static LaneCore of(OrgLane lane, Core core) {
        var mapper = new ObjectMapper().configure(DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES, false);
        var live = new ClaudeLiveStore(ClaudeCodePaths.forConfigDir(lane.configDir()), mapper);
        var store = new AccountStore(storeRoot(lane), mapper);
        var view = new LaneView(core.creds, core.settings::get, l -> l.id().equals(lane.id()));
        return new LaneCore(lane, live, store, new SwapService(live, store, view, core.credentials.getCredentialsPath(), core.oauth), new UsageService(core.oauth, new InferenceProbeUsageClient(), live, store));
    }

    /** The lane's snapshots live under the organisation id, so a renamed launcher does not lose them. */
    static Path storeRoot(OrgLane lane) { return Path.of(System.getProperty("user.home"), "ccsuite", "ccacc", "lane-accounts", lane.id()); }
}
