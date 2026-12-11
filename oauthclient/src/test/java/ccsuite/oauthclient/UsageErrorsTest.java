package ccsuite.oauthclient;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class UsageErrorsTest {

    @Test void a401IsLoggedOutAndSaysSo() {
        var e = new UsageHttpException(401, "");
        assertTrue(UsageErrors.loggedOut(e));
        assertTrue(UsageErrors.terse(e).startsWith("LOGGED OUT"));
    }

    @Test void otherFailuresAreNotLoggedOut() {
        assertFalse(UsageErrors.loggedOut(new UsageHttpException(429, "")));
        assertFalse(UsageErrors.loggedOut(new UsageHttpException(500, "")));
        assertFalse(UsageErrors.loggedOut(new java.io.IOException("timeout")));
        assertEquals("HTTP 500", UsageErrors.terse(new UsageHttpException(500, "")));
    }
}
