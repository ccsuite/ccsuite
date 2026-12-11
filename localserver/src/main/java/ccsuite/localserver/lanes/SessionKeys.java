package ccsuite.localserver.lanes;

import ccsuite.base.util.SessionIds;
import com.fasterxml.jackson.databind.ObjectMapper;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.HexFormat;

/**
 * The session of a Messages request, as one hash: Claude Code's session id, the model, the system prompt and the first message. Two sessions that open with the same words stay two
 * (the session id is in it). The free lane pins a session to an account with it, the paid lane to an organisation: one key, so both pin the same conversation.
 */
public final class SessionKeys {

    private static final ObjectMapper JSON = new ObjectMapper();

    /** The key of the request body; null when the body is not a Messages request. */
    public static String of(byte[] body) {
        try {
            var j = JSON.readTree(body);
            if (!j.has("messages")) return null;
            var raw = SessionIds.of(j.path("metadata").path("user_id").asText("")) + "|" + j.path("model").asText() + "|" + j.path("system") + "|" + j.path("messages").path(0);
            return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(raw.getBytes(StandardCharsets.UTF_8)));
        } catch (Exception e) {
            return null;
        }
    }

    private SessionKeys() {}
}
