package ccsuite.oauthclient;

/** One-line reason a usage fetch failed — distinguishes transient (rate-limit/5xx) from
 *  anything else, so a failure doesn't collapse into an undifferentiated "unknown". */
public final class UsageErrors {

    private UsageErrors() {}

    /** True when the server rejected the login itself (HTTP 401 after the token refresh was already tried): the account is logged out and only a new login fixes it. */
    public static boolean loggedOut(Throwable e) {
        return e instanceof UsageHttpException h && h.status == 401;
    }

    public static String terse(Throwable e) {
        if (loggedOut(e)) return "LOGGED OUT (HTTP 401) — log in to this account again";
        if (e instanceof UsageHttpException h)
            return h.status == 429 ? "rate-limited (HTTP 429) — transient, try again shortly" : "HTTP " + h.status;
        return String.valueOf(e.getMessage());
    }
}
