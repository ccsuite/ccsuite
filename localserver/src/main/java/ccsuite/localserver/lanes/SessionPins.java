package ccsuite.localserver.lanes;

import com.fasterxml.jackson.databind.ObjectMapper;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.time.Duration;
import java.time.Instant;
import java.util.*;

/**
 * Where each session was last served, WITH WHEN: a bounded, thread-safe memory from a {@link SessionKeys session key} to a place. The free lane remembers the ACCOUNT (its web chat lives
 * there), the paid lane the ORGANISATION (the prompt cache is the organisation's). The age of a pin is what lets a lane decide things (a paid conversation untouched for longer than the cache
 * lives has nothing left to protect and may be balanced again). {@link #file} makes it survive a crash: every pin is one line {@code {ts,key,place}} appended to a file, and the file is read back
 * (newest line per key, nothing older than {@code maxAge}) when the lane starts. A torn last line from a crash is skipped.
 */
public final class SessionPins {

    public static final int LIMIT = 500;
    static final ObjectMapper JSON = new ObjectMapper();

    public record Pin(String place, Instant at) {}

    private final Map<String, Pin> pins = Collections.synchronizedMap(new LinkedHashMap<>(16, 0.75f, true) {
        @Override protected boolean removeEldestEntry(Map.Entry<String, Pin> e) { return size() > LIMIT; }
    });
    private final Path file;
    /** A pin whose place is the same is written again only when the last write of it is older than this, so a busy session is not a line per request. */
    final Duration rewriteAfter = Duration.ofMinutes(2);
    private final Map<String, Instant> written = new HashMap<>();

    /** Pins kept in memory only. */
    public SessionPins() { this.file = null; }

    private SessionPins(Path file) { this.file = file; }

    /** Pins that survive a restart: read back from {@code file} (younger than {@code maxAge}), and the file is rewritten to just those. */
    public static SessionPins file(Path file, Duration maxAge) {
        var p = new SessionPins(file);
        p.load(maxAge, Instant.now());
        return p;
    }

    void load(Duration maxAge, Instant now) {
        try {
            Files.createDirectories(file.getParent());
            if (!Files.exists(file)) return;
            for (var line : Files.readAllLines(file, StandardCharsets.UTF_8)) {
                try {
                    var j = JSON.readTree(line);
                    var at = Instant.parse(j.path("ts").asText());
                    if (Duration.between(at, now).compareTo(maxAge) > 0) { pins.remove(j.path("key").asText()); continue; }
                    pins.put(j.path("key").asText(), new Pin(j.path("place").asText(), at));
                } catch (Exception torn) { /* a line cut by a crash, or garbage: skip it */ }
            }
            compact();
        } catch (IOException e) {
            System.err.println("ccacc: pins not read from " + file + ": " + e.getMessage());
        }
    }

    /** Rewrites the file to the pins held now (oldest first, so the newest line wins on the next read). */
    synchronized void compact() throws IOException {
        var lines = new ArrayList<String>();
        synchronized (pins) { pins.forEach((k, p) -> lines.add(line(k, p))); }
        Files.createDirectories(file.getParent());
        var tmp = file.resolveSibling(file.getFileName() + ".tmp");
        Files.write(tmp, lines, StandardCharsets.UTF_8);
        Files.move(tmp, file, StandardCopyOption.REPLACE_EXISTING);
    }

    static String line(String key, Pin p) { return JSON.createObjectNode().put("ts", p.at().toString()).put("key", key).put("place", p.place()).toString(); }

    public String get(String key) { var p = pin(key); return p == null ? null : p.place(); }

    /** The place of a pin younger than {@code maxAge}; null when none, or when it is older. */
    public String get(String key, Duration maxAge) {
        var p = pin(key);
        return p == null || Duration.between(p.at(), Instant.now()).compareTo(maxAge) > 0 ? null : p.place();
    }

    public Pin pin(String key) { return key == null ? null : pins.get(key); }

    public void put(String key, String place) { put(key, place, Instant.now()); }

    public void put(String key, String place, Instant at) {
        if (key == null || place == null) return;
        var was = pins.put(key, new Pin(place, at));
        if (file == null) return;
        synchronized (this) {
            var last = written.get(key);
            if (was != null && was.place().equals(place) && last != null && Duration.between(last, at).compareTo(rewriteAfter) < 0) return;
            written.put(key, at);
            try { Files.writeString(file, line(key, new Pin(place, at)) + "\n", StandardCharsets.UTF_8, StandardOpenOption.CREATE, StandardOpenOption.APPEND); }
            catch (IOException e) { System.err.println("ccacc: pin not saved: " + e.getMessage()); }
        }
    }

    public void forget(String key) { if (key != null) pins.remove(key); }

    public int size() { return pins.size(); }
}
