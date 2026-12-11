package ccsuite.localserver.lanes;

import org.junit.jupiter.api.Test;

import java.nio.charset.StandardCharsets;

import static org.junit.jupiter.api.Assertions.*;

class SessionPinsTest {

    static byte[] body(String session, String first) {
        return ("{\"model\":\"m\",\"system\":\"s\",\"metadata\":{\"user_id\":\"{\\\"session_id\\\":\\\"" + session + "\\\"}\"},\"messages\":[{\"role\":\"user\",\"content\":\"" + first + "\"}]}").getBytes(StandardCharsets.UTF_8);
    }

    @Test void theKeyIsStableForOneSessionAndDiffersBetweenSessionsThatOpenAlike() {
        assertEquals(SessionKeys.of(body("a", "hi")), SessionKeys.of(body("a", "hi")));
        assertNotEquals(SessionKeys.of(body("a", "hi")), SessionKeys.of(body("b", "hi")), "the session id is in the key");
        assertNotEquals(SessionKeys.of(body("a", "hi")), SessionKeys.of(body("a", "other")));
        assertNull(SessionKeys.of("{\"nothing\":1}".getBytes(StandardCharsets.UTF_8)), "not a Messages request");
        assertNull(SessionKeys.of("not json".getBytes(StandardCharsets.UTF_8)));
    }

    @Test void aPinIsRememberedAndTheOldestIsForgottenPastTheLimit() {
        var pins = new SessionPins();
        pins.put("first", "orgA");
        for (var i = 0; i < SessionPins.LIMIT; i++) pins.put("k" + i, "orgB");
        assertNull(pins.get("first"), "forgotten first");
        assertEquals("orgB", pins.get("k" + (SessionPins.LIMIT - 1)));
        assertEquals(SessionPins.LIMIT, pins.size());
        pins.put(null, "x");
        assertNull(pins.get(null));
    }

    @org.junit.jupiter.api.Test void pinsSurviveACrashWithTheirTimeAndATornLastLineIsSkipped(@org.junit.jupiter.api.io.TempDir java.nio.file.Path dir) throws Exception {
        var file = dir.resolve("pins").resolve("paid.jsonl");
        var first = SessionPins.file(file, java.time.Duration.ofHours(24));
        var t = java.time.Instant.now().minusSeconds(600);
        first.put("k1", "orgA", t);
        first.put("k2", "orgB");
        first.put("k1", "orgB");
        java.nio.file.Files.writeString(file, "{\"ts\":\"2026-12-11T1", java.nio.charset.StandardCharsets.UTF_8, java.nio.file.StandardOpenOption.APPEND);   // the crash cut a line
        var again = SessionPins.file(file, java.time.Duration.ofHours(24));
        assertEquals("orgB", again.get("k1"), "the newest line of a key wins");
        assertEquals("orgB", again.get("k2"));
        assertNotNull(again.pin("k2").at(), "with its time");
        assertEquals(2, again.size());
    }

    @org.junit.jupiter.api.Test void aPinOlderThanItsHoldOrItsMemoryCountsForNothing(@org.junit.jupiter.api.io.TempDir java.nio.file.Path dir) throws Exception {
        var file = dir.resolve("p.jsonl");
        var p = SessionPins.file(file, java.time.Duration.ofHours(24));
        p.put("old", "orgA", java.time.Instant.now().minus(java.time.Duration.ofHours(30)));
        p.put("cool", "orgA", java.time.Instant.now().minus(java.time.Duration.ofMinutes(90)));
        p.put("warm", "orgA", java.time.Instant.now().minus(java.time.Duration.ofMinutes(5)));
        assertNull(p.get("cool", java.time.Duration.ofMinutes(60)), "the prompt cache is gone: the conversation may be balanced again");
        assertEquals("orgA", p.get("warm", java.time.Duration.ofMinutes(60)));
        var back = SessionPins.file(file, java.time.Duration.ofHours(24));
        assertNull(back.get("old"), "older than the memory: dropped on restart");
        assertEquals("orgA", back.get("cool"));
    }
}
