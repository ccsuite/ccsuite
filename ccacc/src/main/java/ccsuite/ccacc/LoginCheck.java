package ccsuite.ccacc;

import module java.base;
import ccsuite.oauthclient.UsageErrors;
import ccsuite.oauthswap.usage.UsageService;

/**
 * PRP 39: whether an account is still logged in, as the user sees it on the Paid Accounts tab. Only the server's own answer counts: a 401 that survived the token refresh (or no usable token at
 * all) is LOGGED OUT; any other failure (rate limit, network) is UNSURE, never a verdict. The last answer per account is kept for the window to draw.
 */
enum LoginCheck {
    UNKNOWN("login not checked", "#666"), CHECKING("checking the login…", "#666"), OK("logged in", "#2e7d32"), LOGGED_OUT("LOGGED OUT: log in again", "#c62828"), UNSURE("could not tell (try again)", "#8a3b1c");

    final String text, color;

    LoginCheck(String text, String color) { this.text = text; this.color = color; }

    static final Map<String, LoginCheck> seen = new java.util.concurrent.ConcurrentHashMap<>();

    static LoginCheck of(String id) { return seen.getOrDefault(id, UNKNOWN); }

    /** Asks the server in the background, then runs {@code done} (from a background thread). The first call costs one usage read; nothing in Claude Code is touched. */
    static void run(UsageService usage, String id, boolean active, Runnable done) {
        seen.put(id, CHECKING);
        Thread.ofVirtual().start(() -> { seen.put(id, probe(usage, id, active)); done.run(); });
    }

    static LoginCheck probe(UsageService usage, String id, boolean active) {
        try {
            return usage.accountUsage(id, active) == null ? LOGGED_OUT : OK;
        } catch (Exception e) {
            return UsageErrors.loggedOut(e) ? LOGGED_OUT : UNSURE;
        }
    }
}
