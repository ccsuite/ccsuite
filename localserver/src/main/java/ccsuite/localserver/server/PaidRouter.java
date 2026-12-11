package ccsuite.localserver.server;

import ccsuite.oauthclient.AccountUsage;

import java.util.*;

/** What the paid lane needs of whatever picks its accounts: one organisation's {@link AccountRouter}, or {@link MultiOrgRouter} over all of them. */
public interface PaidRouter {

    /** Accounts with headroom, best first. */
    List<String> rankedCandidates();

    Optional<String> tokenFor(String id);

    void invalidateAfter401(String id);

    OptionalDouble weeklyPace();

    void markServed(String id);

    /** The usage the ranking is made from, per account the lane may serve (monitor-only accounts are not in it). */
    Map<String, AccountUsage> servableUsages();

    /** Each account's limit in percent of its quota. */
    Map<String, Double> limitPercents();

    /** The organisation an account is served from ("" when the router knows only one). */
    default String orgOf(String id) { return ""; }

    /** The ranked accounts grouped by organisation, the organisation of the best account first. A router of one organisation is one group. */
    default Map<String, List<String>> rankedByOrg() {
        var by = new LinkedHashMap<String, List<String>>();
        for (var id : rankedCandidates()) by.computeIfAbsent(orgOf(id), k -> new ArrayList<>()).add(id);
        return by;
    }
}
