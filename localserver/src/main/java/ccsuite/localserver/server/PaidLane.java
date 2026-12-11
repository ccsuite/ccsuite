package ccsuite.localserver.server;

import ccsuite.localserver.lanes.Lane;
import ccsuite.localserver.lanes.Result;
import com.sun.net.httpserver.Headers;
import com.sun.net.httpserver.HttpExchange;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.IOException;
import java.io.InputStream;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.List;
import java.util.OptionalDouble;
import java.util.Set;

/**
 * The PAID lane: a passthrough to {@code api.anthropic.com} that injects the OAuth bearer token of an account picked by {@link AccountRouter}'s
 * normalized pace ranking, retrying the next candidate on a retryable status. This is the body of the old {@link ProxyServer}, unchanged in what it does,
 * moved behind {@link Lane} so a port can choose between it and the free lane. Modeled on the LocalWordProxy reference proxy: same header
 * stripping, same per-chunk SSE-safe streaming.
 */
public final class PaidLane implements Lane {

    private static final Logger log = LoggerFactory.getLogger(PaidLane.class);

    static final String API = "https://api.anthropic.com";
    static final String OAUTH_BETA = "oauth-2025-04-20";
    static final String DEFAULT_ANTHROPIC_VERSION = "2023-06-01";
    static final String USER_AGENT = "cclocalserver/1.0";

    static final Set<String> HOP = Set.of("host", "content-length", "connection", "authorization", "x-api-key",
            "accept-encoding", "transfer-encoding", "upgrade", "keep-alive", "te", "proxy-connection");
    static final Set<Integer> RETRY = Set.of(401, 403, 429, 500, 502, 503, 529);

    /** HTTP/1.1: one connection per call in flight. Under overload (about 100 calls in flight on one account, measured 2026-12-02)
     *  HTTP/2's single shared connection lost 93 of 100 calls to RST_STREAM, HTTP/1.1 lost 56; below that they are equally fast. */
    private static final HttpClient HTTP = HttpClient.newBuilder().version(HttpClient.Version.HTTP_1_1).connectTimeout(Duration.ofSeconds(30)).build();

    final PaidRouter router;
    /** Where each conversation was last served (its organisation): the prompt cache is the organisation's, so a conversation stays in one while it has room, as the free lane keeps one on its account. */
    volatile ccsuite.localserver.lanes.SessionPins pins = new ccsuite.localserver.lanes.SessionPins();
    /** A conversation untouched for longer than this has lost its prompt cache anyway, so it may be balanced to any organisation again. Read on every request. */
    volatile java.util.function.Supplier<java.time.Duration> pinHold = () -> java.time.Duration.ofMinutes(60);

    public PaidLane pins(ccsuite.localserver.lanes.SessionPins pins, java.util.function.Supplier<java.time.Duration> hold) { this.pins = pins; this.pinHold = hold; return this; }
    /** The one account this lane may use, or null/blank for the usual ranking. Read on every request, so it changes at once. */
    volatile java.util.function.Supplier<String> pin = () -> null;

    public PaidLane(PaidRouter router) { this.router = router; }

    /**
     * The order to try accounts in. A conversation already served in an organisation tries that organisation's accounts first (best first, spread over what is in flight) and only then the
     * others; with none of its organisation's accounts having room it goes to the best of the rest, and the next served call pins it there. A new conversation takes the ranking as it is.
     */
    static List<String> order(List<String> ranked, java.util.function.Function<String, String> orgOf, String pinnedOrg, java.util.function.UnaryOperator<List<String>> spread) {
        if (pinnedOrg == null) return spread.apply(ranked);
        var within = ranked.stream().filter(id -> pinnedOrg.equals(orgOf.apply(id))).toList();
        if (within.isEmpty()) return spread.apply(ranked);
        var rest = ranked.stream().filter(id -> !pinnedOrg.equals(orgOf.apply(id))).toList();
        var out = new java.util.ArrayList<>(spread.apply(within));
        out.addAll(spread.apply(rest));
        return out;
    }

    public PaidLane pin(java.util.function.Supplier<String> pin) { this.pin = pin; return this; }

    /**
     * The accounts to try, best first: the ranking, or with a pin ONLY the pinned account, and only if it has headroom and can serve (otherwise nothing: the request
     * is refused, never moved to another account, so a measured run on one account is either on it or visibly not).
     */
    static List<String> candidates(List<String> ranked, String pinned) {
        if (pinned == null || pinned.isBlank()) return ranked;
        return ranked.contains(pinned) ? List.of(pinned) : List.of();
    }

    @Override public String name() { return "paid"; }

    @Override public boolean available() { return router != null; }

    @Override public boolean hasHeadroom() { return !router.rankedCandidates().isEmpty(); }

    @Override public OptionalDouble weeklyPace() { return router.weeklyPace(); }

    @Override public Result send(HttpExchange ex, byte[] body) throws Exception {
        var method = ex.getRequestMethod();
        var path = ex.getRequestURI().getRawPath();
        var pinned = pin.get();
        var isPinned = pinned != null && !pinned.isBlank();
        var key = ccsuite.localserver.lanes.SessionKeys.of(body);
        var ranked = router.rankedCandidates();
        var candidates = isPinned ? candidates(InFlight.spread(ranked), pinned) : order(ranked, router::orgOf, pins.get(key, pinHold.get()), InFlight::spread);
        if (candidates.isEmpty()) return fail(ex, 503, isPinned ? "the pinned paid account " + pinned + " has no headroom or cannot serve; not falling back to another account" : "no eligible account with headroom");
        var lastStatus = 0;
        var lastWhy = "no account could be tried";
        for (var i = 0; i < candidates.size(); i++) {
            var id = candidates.get(i);
            var tokenOpt = router.tokenFor(id);
            if (tokenOpt.isEmpty()) continue;
            InFlight.begin(id);   // until the answer has been streamed out: that is how long the account is busy with it
            try {
                HttpResponse<InputStream> r;
                try {
                    r = HTTP.send(build(method, API + ex.getRequestURI(), body, ex.getRequestHeaders(), tokenOpt.get()), HttpResponse.BodyHandlers.ofInputStream());
                } catch (IOException e) {
                    lastStatus = 502; lastWhy = "proxy error: " + e;
                    continue;
                }
                log.info("{} {} [{}] -> {}", method, path, id, r.statusCode());
                var last = i == candidates.size() - 1;
                if (RETRY.contains(r.statusCode()) && !last) {
                    if (r.statusCode() == 401) router.invalidateAfter401(id);
                    lastStatus = r.statusCode(); lastWhy = "account " + id + " answered " + r.statusCode();
                    r.body().close();
                    continue;
                }
                router.markServed(id);
                if (r.statusCode() < 400 && key != null) {
                    var org = router.orgOf(id);
                    var was = pins.get(key);
                    pins.put(key, org);
                    if (was != null && !was.equals(org)) log.info("conversation {} moved from organisation {} to {}: its prompt cache starts again", key.substring(0, 8), was, org);
                }
                stream(r, ex);
                return Result.done(r.statusCode(), id);
            } finally {
                InFlight.end(id);
            }
        }
        return fail(ex, lastStatus == 0 ? 502 : lastStatus, lastWhy);
    }

    /** The client gets the failure now, as it is: there is no other lane or account to move to. */
    static Result fail(HttpExchange ex, int status, String message) throws IOException {
        respond(ex, status, message);
        return Result.done(status);
    }

    static HttpRequest build(String method, String url, byte[] body, Headers in, String token) {
        var b = HttpRequest.newBuilder(URI.create(url));
        in.forEach((k, vs) -> { if (!HOP.contains(k.toLowerCase()) && !vs.isEmpty()) b.header(k, vs.get(0)); });
        b.header("authorization", "Bearer " + token);
        b.header("anthropic-beta", OAUTH_BETA);
        b.header("user-agent", USER_AGENT);
        b.header("accept-encoding", "identity");
        if (in.keySet().stream().noneMatch(k -> k.equalsIgnoreCase("anthropic-version")))
            b.header("anthropic-version", DEFAULT_ANTHROPIC_VERSION);
        var noBody = method.equals("GET") || method.equals("HEAD");
        var callerEncoded = in.keySet().stream().anyMatch(k -> k.equalsIgnoreCase("content-encoding"));
        var zip = !noBody && !callerEncoded && Gzip.worth(body);   // the upload is the bottleneck on a slow uplink (see Gzip)
        if (zip) b.header("content-encoding", "gzip");
        var pub = noBody ? HttpRequest.BodyPublishers.noBody() : HttpRequest.BodyPublishers.ofByteArray(zip ? Gzip.of(body) : body);
        return b.method(method, pub).build();
    }

    static void stream(HttpResponse<InputStream> r, HttpExchange ex) throws IOException {
        r.headers().map().forEach((k, vs) -> {
            var lk = k.toLowerCase();
            if (!lk.equals("content-length") && !lk.equals("transfer-encoding") && !lk.equals("content-encoding")
                    && !lk.equals("connection") && !lk.startsWith(":"))
                vs.forEach(v -> ex.getResponseHeaders().add(k, v));
        });
        ex.sendResponseHeaders(r.statusCode(), 0);
        try (var isr = r.body(); var out = ex.getResponseBody()) {
            var buf = new byte[8192];
            int n;
            while ((n = isr.read(buf)) != -1) { out.write(buf, 0, n); out.flush(); } // flush per-chunk = live SSE
        }
    }

    static void respond(HttpExchange ex, int code, String msg) throws IOException {
        var b = msg.getBytes(StandardCharsets.UTF_8);
        ex.sendResponseHeaders(code, b.length);
        try (var out = ex.getResponseBody()) { out.write(b); }
    }
}
