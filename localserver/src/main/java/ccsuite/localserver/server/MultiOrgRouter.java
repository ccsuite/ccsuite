package ccsuite.localserver.server;

import ccsuite.oauthclient.AccountUsage;
import ccsuite.oauthswap.usage.RatioBalancer;

import java.util.*;
import java.util.function.Supplier;

/**
 * The paid accounts of ALL organisations as one router: every organisation keeps its own {@link PaidRouter} (its own login folder, tokens and usage service), and the ranking is made over
 * all of their accounts together by the same {@link RatioBalancer} one organisation uses. Which organisation an account belongs to is what the paid lane pins a conversation to.
 * The members are asked for on every call, so an organisation that appears or goes is followed without a restart.
 */
public final class MultiOrgRouter implements PaidRouter {

    static final double MIN_HEADROOM = 5.0;

    final Supplier<Map<String, PaidRouter>> members;

    public MultiOrgRouter(Supplier<Map<String, PaidRouter>> members) { this.members = members; }

    @Override public Map<String, AccountUsage> servableUsages() {
        var all = new LinkedHashMap<String, AccountUsage>();
        members.get().values().forEach(r -> all.putAll(r.servableUsages()));
        return all;
    }

    @Override public Map<String, Double> limitPercents() {
        var all = new LinkedHashMap<String, Double>();
        members.get().values().forEach(r -> all.putAll(r.limitPercents()));
        return all;
    }

    @Override public List<String> rankedCandidates() { return RatioBalancer.rank(servableUsages(), limitPercents(), MIN_HEADROOM); }

    @Override public String orgOf(String id) {
        for (var e : members.get().entrySet()) if (e.getValue().servableUsages().containsKey(id) || e.getValue().limitPercents().containsKey(id)) return e.getKey();
        return "";
    }

    @Override public Optional<String> tokenFor(String id) { return member(id).flatMap(r -> r.tokenFor(id)); }

    @Override public void invalidateAfter401(String id) { member(id).ifPresent(r -> r.invalidateAfter401(id)); }

    @Override public void markServed(String id) { member(id).ifPresent(r -> r.markServed(id)); }

    @Override public OptionalDouble weeklyPace() {
        return members.get().values().stream().map(PaidRouter::weeklyPace).filter(OptionalDouble::isPresent).mapToDouble(OptionalDouble::getAsDouble).min();
    }

    Optional<PaidRouter> member(String id) {
        var org = orgOf(id);
        return Optional.ofNullable(members.get().get(org));
    }
}
