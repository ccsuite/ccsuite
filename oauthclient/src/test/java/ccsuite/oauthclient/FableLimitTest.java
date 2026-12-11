package ccsuite.oauthclient;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

/** An Ultra plan answers with no five_hour window and a weekly_scoped limit for Fable; every other plan has no Fable. Invented numbers. */
class FableLimitTest {
    static final ObjectMapper J = new ObjectMapper();

    @Test void ultraAnswerGivesTheFableShareAndNoFiveHour() throws Exception {
        var u = OAuthUsageClient.parseUsage(J.readTree("""
            {"seven_day":{"utilization":41.0,"resets_at":"2030-01-08T13:00:00+00:00"},
             "limits":[{"kind":"weekly_all","percent":41,"scope":null},
                       {"kind":"weekly_scoped","percent":62,"percent_precise":61.5,"scope":{"model":{"display_name":"Fable"}}}]}"""));
        assertNull(u.fiveHourPct());
        assertEquals(41.0, u.sevenDayPct());
        assertEquals(61.5, u.fablePct());
    }

    @Test void aPlanWithoutAFableLimitHasNone() throws Exception {
        var u = OAuthUsageClient.parseUsage(J.readTree("""
            {"five_hour":{"utilization":10.0},"seven_day":{"utilization":20.0},"limits":[{"kind":"session","percent":10,"scope":null},{"kind":"weekly_scoped","percent":5,"scope":{"model":{"display_name":"Opus"}}}]}"""));
        assertNull(u.fablePct());
        assertNull(OAuthUsageClient.parseUsage(J.readTree("{}")).fablePct());
    }
}
