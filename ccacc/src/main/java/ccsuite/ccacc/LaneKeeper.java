package ccsuite.ccacc;

import module java.base;
import ccsuite.accounts.AccountStore;
import ccsuite.oauthclient.OAuthCredentials;
import com.fasterxml.jackson.databind.JsonNode;

/**
 * Looks after the logins of one lane outside the normal folder, so the lane's own tokens stay alive and in one place:
 * (1) moves the snapshot of each of its accounts out of the old shared store into the lane's own (moved, not copied: a refresh token exists in ONE place, or the first refresh would
 * kill the other copy); (2) when the lane's folder holds no login yet and exactly one account of the lane is saved, installs it, so that lane's launcher starts logged in;
 * (3) when the login in the folder has expired while nobody used it (access tokens last hours), refreshes it and writes the new one back, but only if the file is still what
 * was read (a running Claude Code that refreshed it first wins) and re-saves the account's snapshot.
 */
final class LaneKeeper {

    final LaneCore lane;
    final AccountStore shared;
    final UnaryOperator<JsonNode> refresh;

    LaneKeeper(LaneCore lane, AccountStore shared, UnaryOperator<JsonNode> refresh) { this.lane = lane; this.shared = shared; this.refresh = refresh; }

    /** One pass; each thing done is a line. Never throws for one account's trouble: the next pass tries again. */
    List<String> pass() {
        var done = new ArrayList<String>();
        try {
            adopt(done);
            seed(done);
            keep(done);
            capture(done);
        } catch (Exception e) {
            done.add("lane " + lane.lane.launcher() + ": " + e);
        }
        return done;
    }

    void adopt(List<String> done) throws IOException {
        for (var c : lane.swap.eligible()) {
            if (lane.store.isRegistered(c.id()) || !shared.isRegistered(c.id())) continue;
            lane.store.save(shared.load(c.id()));
            shared.remove(c.id());
            done.add("moved the saved login of " + c.id() + " into lane " + lane.lane.launcher());
        }
    }

    void seed(List<String> done) throws IOException {
        if (lane.live.hasLogin()) return;
        var saved = new ArrayList<String>();
        for (var c : lane.swap.servable()) if (lane.store.isRegistered(c.id())) saved.add(c.id());
        if (saved.size() != 1) return;
        lane.swap.switchTo(saved.getFirst());
        done.add("logged lane " + lane.lane.launcher() + " in as " + saved.getFirst());
    }

    /** Who the lane's folder is logged in as; the swap service tells by the tokens' owner, a test says it directly. */
    ThrowingSupplier<String> activeId;

    interface ThrowingSupplier<T> { T get() throws IOException; }

    /**
     * After a /login inside the lane's launcher (or any refresh Claude Code did), the login in the folder is newer than the saved one: it is saved over it, so the lane's snapshot
     * is never a dead login while the folder holds a live one. Only for the account the folder is logged in as.
     */
    void capture(List<String> done) throws IOException {
        var now = lane.live.readCredentials();
        if (now == null) return;
        var id = (activeId != null ? activeId : (ThrowingSupplier<String>) lane.swap::detectActiveId).get();
        if (id == null || !lane.store.isRegistered(id)) return;
        var saved = lane.store.load(id);
        if (now.equals(saved.credentials())) return;
        lane.store.save(saved.credentials(now).oauthAccount(lane.live.readOauthAccount()));
        done.add("saved the current login of lane " + lane.lane.launcher() + " (" + id + ")");
    }

    void keep(List<String> done) throws IOException {
        var seen = lane.live.readCredentials();
        if (seen == null || !OAuthCredentials.expired(seen)) return;
        var fresh = refresh.apply(seen);
        if (fresh == null) return;
        if (!seen.equals(lane.live.readCredentials())) { done.add("lane " + lane.lane.launcher() + ": Claude Code refreshed the login itself, left as it is"); return; }
        lane.live.writeCredentials(fresh);
        var id = lane.swap.detectActiveId();
        if (id != null && lane.store.isRegistered(id)) lane.store.save(lane.store.load(id).credentials(fresh));
        done.add("refreshed the login of lane " + lane.lane.launcher() + (id == null ? "" : " (" + id + ")"));
    }
}
