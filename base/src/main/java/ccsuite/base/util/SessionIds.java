package ccsuite.base.util;

import com.fasterxml.jackson.databind.ObjectMapper;

/** Claude Code's session id out of a request's {@code metadata.user_id}: one place for the free lane, the paid lane and the web proxy. */
public final class SessionIds {

    private static final ObjectMapper JSON = new ObjectMapper();

    /** The id from a JSON user_id (field session_id) or the older {@code user_..._session_ID} text; "" when there is none. */
    public static String of(String userId) {
        if (userId == null || userId.isBlank()) return "";
        try {
            var id = JSON.readTree(userId).path("session_id").asText("");
            if (!id.isEmpty()) return id;
        } catch (Exception e) { /* not JSON: the older shape */ }
        var at = userId.lastIndexOf("_session_");
        return at < 0 ? "" : userId.substring(at + 9);
    }

    private SessionIds() {}
}
