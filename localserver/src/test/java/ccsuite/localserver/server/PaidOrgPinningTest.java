package ccsuite.localserver.server;

import ccsuite.oauthclient.AccountUsage;
import org.junit.jupiter.api.Test;

import java.util.*;
import java.util.function.UnaryOperator;

import static org.junit.jupiter.api.Assertions.*;

/** pclaude over several organisations: a conversation stays in its organisation while it has room, a new one takes the best account of all. */
class PaidOrgPinningTest {

    static final Map<String, String> ORG = Map.of("a1", "A", "a2", "A", "b1", "B", "b2", "B");
    static final UnaryOperator<List<String>> AS_IS = l -> l;

    @Test void aNewConversationTakesTheRankingAsItIs() {
        assertEquals(List.of("b1", "a1", "a2", "b2"), PaidLane.order(List.of("b1", "a1", "a2", "b2"), ORG::get, null, AS_IS));
    }

    @Test void aPinnedConversationTriesItsOrganisationFirstThenTheRest() {
        assertEquals(List.of("a1", "a2", "b1", "b2"), PaidLane.order(List.of("b1", "a1", "a2", "b2"), ORG::get, "A", AS_IS));
    }

    @Test void aPinnedOrganisationWithNoRoomMovesTheConversationToTheBestOfTheRest() {
        assertEquals(List.of("b1", "b2"), PaidLane.order(List.of("b1", "b2"), ORG::get, "A", AS_IS), "nothing of A has room: the ranking decides, and the next served call re-pins it");
    }

    /** A router of two organisations whose usages are given; only what the lane and MultiOrgRouter ask of it. */
    record Fake(Map<String, AccountUsage> usages, Map<String, Double> limits) implements PaidRouter {
        public List<String> rankedCandidates() { return List.copyOf(usages.keySet()); }
        public Optional<String> tokenFor(String id) { return Optional.of("token-" + id); }
        public void invalidateAfter401(String id) { }
        public OptionalDouble weeklyPace() { return OptionalDouble.of(usages.size()); }
        public void markServed(String id) { }
        public Map<String, AccountUsage> servableUsages() { return usages; }
        public Map<String, Double> limitPercents() { return limits; }
    }

    @Test void oneRouterOverAllOrganisationsKnowsWhereEachAccountIsAndRoutesTokensToIt() {
        var a = new Fake(Map.of("a1", new AccountUsage(10.0, null, 10.0, null, 10.0)), Map.of("a1", 95.0));
        var b = new Fake(Map.of("b1", new AccountUsage(10.0, null, 10.0, null, 10.0)), Map.of("b1", 95.0));
        var members = new LinkedHashMap<String, PaidRouter>();
        members.put("A", a);
        members.put("B", b);
        var multi = new MultiOrgRouter(() -> members);
        assertEquals("A", multi.orgOf("a1"));
        assertEquals("B", multi.orgOf("b1"));
        assertEquals(Optional.of("token-b1"), multi.tokenFor("b1"));
        assertEquals(Set.of("a1", "b1"), new HashSet<>(multi.rankedCandidates()));
        assertEquals(Set.of("A", "B"), multi.rankedByOrg().keySet());
        members.remove("B");
        assertEquals(List.of("a1"), multi.rankedCandidates(), "an organisation that goes is followed at once");
    }
}
