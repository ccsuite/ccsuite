package ccsuite.localserver.server;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.util.zip.GZIPOutputStream;

/**
 * Request bodies to Anthropic go gzip-compressed ({@code Content-Encoding: gzip}, which the Messages API accepts; checked
 * 2026-12-02: same answer, same usage). A prompt cache saves Anthropic's work, not the upload: every call still sends the
 * whole system prompt. On an uplink of about 165 KB/s a 91 KB request allowed at most about 1.8 calls a second, whatever the
 * number of accounts; gzipped it is 33 KB (35%). Small bodies are sent as they are.
 */
public final class Gzip {
    /** Below this a body is not worth compressing. */
    public static final int MIN_BYTES = 2048;

    private Gzip() {}

    public static boolean worth(byte[] body) { return body != null && body.length >= MIN_BYTES; }

    public static byte[] of(byte[] body) {
        var out = new ByteArrayOutputStream(body.length / 3 + 64);
        try (var gz = new GZIPOutputStream(out)) { gz.write(body); }
        catch (IOException e) { throw new UncheckedIOException(e); }
        return out.toByteArray();
    }
}
