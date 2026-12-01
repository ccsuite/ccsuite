package ccsuite.localserver.server;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;

class InFlightTest {
    @AfterEach void clear() { InFlight.N.clear(); }

    static void busy(String id, int n) { for (var i = 0; i < n; i++) InFlight.begin(id); }

    @Test void quietTrafficKeepsTheRanking() {
        busy("ann", InFlight.SOFT_CAP - 1);
        assertEquals(List.of("ann", "bob", "cat"), InFlight.spread(List.of("ann", "bob", "cat")));
    }

    @Test void aFullAccountMovesBehindTheOnesWithRoom() {
        busy("ann", InFlight.SOFT_CAP);
        assertEquals(List.of("bob", "cat", "ann"), InFlight.spread(List.of("ann", "bob", "cat")));
    }

    @Test void whenAllAreFullTheLeastLoadedGoesFirst() {
        busy("ann", InFlight.SOFT_CAP + 3);
        busy("bob", InFlight.SOFT_CAP + 1);
        busy("cat", InFlight.SOFT_CAP + 2);
        assertEquals(List.of("bob", "cat", "ann"), InFlight.spread(List.of("ann", "bob", "cat")));
    }

    @Test void aBurstSpreadsOverAllAccounts() {
        var ranked = List.of("ann", "bob", "cat", "dan");
        for (var call = 0; call < 4 * InFlight.SOFT_CAP; call++) InFlight.begin(InFlight.spread(ranked).getFirst());
        for (var id : ranked) assertEquals(InFlight.SOFT_CAP, InFlight.of(id));
    }

    @Test void endReleasesTheSlot() {
        busy("ann", InFlight.SOFT_CAP);
        InFlight.end("ann");
        assertEquals(List.of("ann", "bob"), InFlight.spread(List.of("ann", "bob")));
    }
}
