package ccsuite.localserver.server;

import org.junit.jupiter.api.Test;

import java.io.ByteArrayInputStream;
import java.util.zip.GZIPInputStream;

import static org.junit.jupiter.api.Assertions.*;

class GzipTest {
    @Test void roundTripsAndShrinksAPrompt() throws Exception {
        var prompt = ("{\"system\":[{\"type\":\"text\",\"text\":\"" + "Be kind and brief to everyone who writes. ".repeat(500) + "\"}]}").getBytes("UTF-8");
        var zipped = Gzip.of(prompt);
        assertTrue(zipped.length < prompt.length / 3, "a repetitive prompt shrinks well: " + zipped.length + " of " + prompt.length);
        try (var in = new GZIPInputStream(new ByteArrayInputStream(zipped))) { assertArrayEquals(prompt, in.readAllBytes()); }
    }

    @Test void smallBodiesAreNotWorthIt() {
        assertFalse(Gzip.worth(new byte[Gzip.MIN_BYTES - 1]));
        assertFalse(Gzip.worth(null));
        assertTrue(Gzip.worth(new byte[Gzip.MIN_BYTES]));
    }
}
