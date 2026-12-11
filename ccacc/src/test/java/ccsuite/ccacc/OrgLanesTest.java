package ccsuite.ccacc;

import module java.base;
import ccsuite.base.model.CCAPICredential;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class OrgLanesTest {

    static CCAPICredential acct(String id, String org, int tier) { return new CCAPICredential().id(id).orgId(org).tier(tier); }

    final List<CCAPICredential> all = List.of(acct("F1", "f-org-1", 0), acct("F2", "f-org-2", 0), acct("Y1", "zed-org", 1), acct("U1", "orga-org", 1), acct("U2", "orga-org", 1), acct("U3", "orga-org", 1));

    @Test void oneFreeLaneThenTheBiggestPaidOrgAsMainThenTheOthers() {
        var l = OrgLanes.of(all, new CcaccSettings()).lanes;
        assertEquals(List.of("free", "orga-org", "zed-org"), l.stream().map(OrgLane::id).toList());
        assertEquals(List.of("fclaude", "claude", "p2claude"), l.stream().map(OrgLane::launcher).toList());
        assertTrue(l.get(1).main());
        assertNull(l.get(1).configDir(), "the main lane is the normal ~/.claude");
        assertNotNull(l.get(2).configDir());
    }

    @Test void theDeclaredMainWinsAndGetsClaude() {
        var s = new CcaccSettings().mainOrgId("zed-org");
        var l = OrgLanes.of(all, s).lanes;
        assertEquals(List.of("free", "zed-org", "orga-org"), l.stream().map(OrgLane::id).toList());
        assertEquals("claude", l.get(1).launcher());
        assertEquals("p2claude", l.get(2).launcher());
    }

    @Test void aDeclaredNameColourAndLauncherOverrideTheDefaults() {
        var s = new CcaccSettings();
        s.orgLanes().add(OrgLaneDecl.of("zed-org").name("ZED").color("#ff00aa").launcher("yclaude"));
        var zed = OrgLanes.of(all, s).byId("zed-org").orElseThrow();
        assertEquals("ZED", zed.name());
        assertEquals("#ff00aa", zed.color());
        assertEquals("yclaude", zed.launcher());
        assertTrue(zed.configDir().toString().endsWith("yclaude"));
    }

    @Test void accountsGoToTheirLaneAndAFreeAccountIsNeverPaid() {
        var lanes = OrgLanes.of(all, new CcaccSettings());
        assertEquals("free", lanes.laneOf(all.get(0)).id());
        assertEquals("zed-org", lanes.laneOf(all.get(2)).id());
        assertEquals(3, lanes.accountsOf(lanes.byId("orga-org").orElseThrow(), all).size());
        assertEquals(2, lanes.accountsOf(lanes.byId("free").orElseThrow(), all).size());
    }

    @Test void aPaidAccountWithNoOrgJoinsTheMainLane() {
        var x = new ArrayList<>(all);
        x.add(acct("N1", null, 1));
        var lanes = OrgLanes.of(x, new CcaccSettings());
        assertEquals("orga-org", lanes.laneOf(x.getLast()).id());
    }

    @Test void rememberingKeepsTheNamesWhenTheOrderChangesLater() {
        var s = new CcaccSettings();
        assertTrue(OrgLanes.of(all, s).remember(s));
        assertFalse(OrgLanes.of(all, s).remember(s));
        var fewer = all.stream().filter(c -> !c.id().startsWith("U")).toList();   // the dept accounts are gone: zed-org is now the only paid org
        assertEquals("p2claude", OrgLanes.of(fewer, s).byId("zed-org").orElseThrow().launcher(), "its launcher was remembered, not renumbered");
    }

    @Test void noPaidAccountsMeansOnlyTheFreeLane() {
        assertEquals(List.of("free"), OrgLanes.of(List.of(acct("F1", "x", 0)), new CcaccSettings()).lanes.stream().map(OrgLane::id).toList());
    }
}
