package ccsuite.ccacc;

import module java.base;
import ccsuite.accounts.*;
import ccsuite.base.model.CCAPIsCredentials;
import ccsuite.oauthclient.OAuthUsageClient;
import ccsuite.oauthswap.SwapService;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import static org.junit.jupiter.api.Assertions.*;

class LaneKeeperTest {

    final ObjectMapper m = new ObjectMapper();

    JsonNode tokens(String access, String refresh, long expiresAt) {
        try { return m.readTree("{\"claudeAiOauth\":{\"accessToken\":\"%s\",\"refreshToken\":\"%s\",\"expiresAt\":%d}}".formatted(access, refresh, expiresAt)); } catch (Exception e) { throw new RuntimeException(e); }
    }

    record Rig(LaneKeeper keeper, LaneCore lane, AccountStore shared) {}

    Rig rig(Path dir, UnaryOperator<JsonNode> refresh) {
        var creds = new CCAPIsCredentials();
        creds.credentials(new ArrayList<>(List.of(OrgLanesTest.acct("Y1", "zed", 1).email("y@x").trackUsage(true))));
        var view = new LaneView(creds, () -> new CcaccSettings(), l -> l.id().equals("zed"));
        var live = new ClaudeLiveStore(ClaudeCodePaths.forConfigDir(dir.resolve("cfg")), m);
        var store = new AccountStore(dir.resolve("lane"), m);
        var oauth = new OAuthUsageClient(m);
        var lane = new LaneCore(OrgLane.class.cast(OrgLanes.of(creds.credentials(), new CcaccSettings()).byId("zed").orElseThrow()), live, store, new SwapService(live, store, view, null, oauth), null);
        var shared = new AccountStore(dir.resolve("shared"), m);
        return new Rig(new LaneKeeper(lane, shared, refresh), lane, shared);
    }

    @Test void aSnapshotIsMovedIntoTheLanesOwnStoreNotCopied(@TempDir Path dir) throws Exception {
        var r = rig(dir, t -> null);
        r.shared.save(new ClaudeCodeAccount().id("Y1").email("y@x").credentials(tokens("a", "r", 1)));
        var said = r.keeper.pass();
        assertTrue(r.lane.store.isRegistered("Y1"));
        assertFalse(r.shared.isRegistered("Y1"), "one refresh token, one place");
        assertTrue(said.stream().anyMatch(l -> l.contains("moved")), said.toString());
        assertTrue(r.keeper.pass().stream().noneMatch(l -> l.contains("moved")), "and only once");
    }

    @Test void anExpiredLoginIsRefreshedAndWrittenBack(@TempDir Path dir) throws Exception {
        var fresh = tokens("new", "r2", System.currentTimeMillis() + 3_600_000);
        var r = rig(dir, t -> fresh);
        r.lane.live.writeCredentials(tokens("old", "r1", System.currentTimeMillis() - 1000));
        assertTrue(r.keeper.pass().stream().anyMatch(l -> l.contains("refreshed")));
        assertEquals("new", r.lane.live.readCredentials().at("/claudeAiOauth/accessToken").asText());
    }

    @Test void aLoginMadeInTheFolderReplacesTheDeadSavedOne(@TempDir Path dir) throws Exception {
        var r = rig(dir, t -> null);
        r.lane.store.save(new ClaudeCodeAccount().id("Y1").email("y@x").credentials(tokens("dead", "r0", 1)));
        r.keeper.activeId = () -> "Y1";
        r.lane.live.writeCredentials(tokens("fresh", "r5", System.currentTimeMillis() + 3_600_000));
        assertTrue(r.keeper.pass().stream().anyMatch(l -> l.contains("saved the current login")));
        assertEquals("fresh", r.lane.store.load("Y1").credentials().at("/claudeAiOauth/accessToken").asText());
        assertTrue(r.keeper.pass().stream().noneMatch(l -> l.contains("saved the current login")), "and only when it differs");
    }

    @Test void aLoginThatIsStillGoodIsLeftAlone(@TempDir Path dir) throws Exception {
        var calls = new int[1];
        var r = rig(dir, t -> { calls[0]++; return null; });
        r.lane.live.writeCredentials(tokens("ok", "r1", System.currentTimeMillis() + 3_600_000));
        r.keeper.pass();
        assertEquals(0, calls[0]);
    }

    @Test void whenClaudeCodeRefreshedItFirstItsLoginWins(@TempDir Path dir) throws Exception {
        var holder = new Rig[1];
        var r = rig(dir, t -> { try { holder[0].lane.live.writeCredentials(tokens("claudes", "r9", System.currentTimeMillis() + 3_600_000)); } catch (Exception e) { throw new RuntimeException(e); } return tokens("ours", "r2", 1); });
        holder[0] = r;
        r.lane.live.writeCredentials(tokens("old", "r1", System.currentTimeMillis() - 1000));
        r.keeper.pass();
        assertEquals("claudes", r.lane.live.readCredentials().at("/claudeAiOauth/accessToken").asText());
    }
}
