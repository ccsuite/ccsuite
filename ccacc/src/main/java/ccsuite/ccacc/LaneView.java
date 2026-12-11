package ccsuite.ccacc;

import module java.base;
import ccsuite.base.model.CCAPICredential;
import ccsuite.base.model.CCAPIsCredentials;

/**
 * The accounts of ONE lane, as a live window onto the shared account list: every read asks the lane model again, so an account added, removed or moved to another organisation shows in
 * the lane's switcher and watcher at once. A lane's {@link ccsuite.oauthswap.SwapService} is given this instead of the whole list, which is what keeps it from ever switching a login
 * to an account of another organisation (that logged the other organisation out of Claude Code).
 */
final class LaneView extends CCAPIsCredentials {

    final CCAPIsCredentials master;
    final Supplier<CcaccSettings> settings;
    final Predicate<OrgLane> pick;

    LaneView(CCAPIsCredentials master, Supplier<CcaccSettings> settings, Predicate<OrgLane> pick) { this.master = master; this.settings = settings; this.pick = pick; }

    @Override public List<CCAPICredential> credentials() {
        var all = master.credentials();
        var lanes = OrgLanes.of(all, settings.get());
        return lanes.lanes.stream().filter(pick).findFirst().map(l -> lanes.accountsOf(l, all)).orElse(List.of());
    }
}
