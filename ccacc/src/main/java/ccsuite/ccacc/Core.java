package ccsuite.ccacc;

import ccsuite.accounts.AccountStore;
import ccsuite.accounts.ClaudeCodePaths;
import ccsuite.accounts.ClaudeLiveStore;
import ccsuite.base.config.CredentialsManager;
import ccsuite.base.model.CCAPIsCredentials;
import ccsuite.oauthclient.InferenceProbeUsageClient;
import ccsuite.oauthclient.OAuthUsageClient;
import ccsuite.oauthswap.SwapService;
import ccsuite.oauthswap.usage.OAuthUsageSource;
import ccsuite.oauthswap.usage.UsageService;
import com.fasterxml.jackson.databind.DeserializationFeature;
import com.fasterxml.jackson.databind.ObjectMapper;

import java.util.concurrent.CopyOnWriteArrayList;

/**
 * What every part shares: the login files, the saved accounts and ONE usage service, so the watcher,
 * the widget and the proxy keep one per-account probe cooldown between them instead of probing three times.
 */
final class Core {

    final CredentialsManager credentials = new CredentialsManager();
    /** The accounts as loaded, one object shared by the switcher and the account manager, so an edit is seen by both at once. */
    final CCAPIsCredentials creds;
    final ClaudeLiveStore live;
    final AccountStore store;
    final SwapService swap;
    final OAuthUsageClient oauth;
    final UsageService usage;
    final OAuthUsageSource usageSource;
    /** The live settings (the app puts its own object here once it has loaded them), read by every lane view. */
    final java.util.concurrent.atomic.AtomicReference<CcaccSettings> settings = new java.util.concurrent.atomic.AtomicReference<>(new CcaccSettingsStore().load());
    /** The lanes that are not in Claude Code's normal folder, by lane id; built when asked. */
    final java.util.Map<String, LaneCore> laneCores = new java.util.concurrent.ConcurrentHashMap<>();

    Core() throws Exception {
        var mapper = new ObjectMapper().configure(DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES, false);
        live = new ClaudeLiveStore(ClaudeCodePaths.defaults(), mapper);
        store = new AccountStore(AccountStore.defaultStoreRoot(), mapper);
        creds = credentials.credentialsFileExists() ? credentials.load() : new CCAPIsCredentials();   // a new machine has no accounts yet
        creds.credentials(new CopyOnWriteArrayList<>(creds.credentials()));
        // The switcher of the normal folder sees only the accounts of the lane that owns it: a switch never crosses organisations.
        swap = new SwapService(live, store, new LaneView(creds, settings::get, l -> l.paid() && l.configDir() == null), credentials.getCredentialsPath());
        oauth = new OAuthUsageClient(mapper);
        usage = new UsageService(oauth, new InferenceProbeUsageClient(), live, store);
        usageSource = new OAuthUsageSource(usage, credentials);
    }

    /** The lanes now: from the accounts and the live settings. */
    OrgLanes lanes() { return OrgLanes.of(creds.credentials(), settings.get()); }

    /** The lane core of a paid lane outside the normal folder, made once; null for the lane in the normal folder (that one is this Core) and for the free lane. */
    LaneCore laneCore(OrgLane l) {
        if (l.free() || l.configDir() == null) return null;
        return laneCores.compute(l.id(), (id, have) -> have != null && have.lane.configDir().equals(l.configDir()) ? have : LaneCore.of(l, this));
    }
}
