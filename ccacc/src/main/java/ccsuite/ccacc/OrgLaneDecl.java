package ccsuite.ccacc;

import com.fasterxml.jackson.annotation.JsonAutoDetect;
import lombok.Data;
import lombok.experimental.Accessors;

/**
 * What the user declared (or what ccacc first chose and then remembered) for one paid organisation lane, in {@code settings.json}. A blank field means "the default".
 * Remembering the first choice keeps a lane's launcher name, colour and config dir the same when accounts are added or removed later.
 */
@Data
@Accessors(fluent = true, chain = true)
@JsonAutoDetect(fieldVisibility = JsonAutoDetect.Visibility.ANY, getterVisibility = JsonAutoDetect.Visibility.NONE, isGetterVisibility = JsonAutoDetect.Visibility.NONE)
public class OrgLaneDecl {
    String orgId = "", name = "", color = "", launcher = "", configDir = "";
    /** False hides the lane's button from the widget (the lane and its accounts stay). */
    boolean show = true;
    /** False switches the lane off: its button is hidden, its watcher and token keeper do not run, its accounts stay saved. */
    boolean enabled = true;
    /** This lane's own watcher mode (auto, locked, paused); blank follows the global mode. Not used by the lane in Claude Code's own folder, which follows the global mode. */
    String mode = "";

    static OrgLaneDecl of(String orgId) { return new OrgLaneDecl().orgId(orgId); }
}
