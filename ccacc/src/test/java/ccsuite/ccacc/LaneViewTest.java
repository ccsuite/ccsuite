package ccsuite.ccacc;

import module java.base;
import ccsuite.base.model.CCAPIsCredentials;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class LaneViewTest {

    final CCAPIsCredentials master = new CCAPIsCredentials().credentials(new ArrayList<>(List.of(OrgLanesTest.acct("F1", "f", 0), OrgLanesTest.acct("U1", "orga", 1), OrgLanesTest.acct("U2", "orga", 1), OrgLanesTest.acct("Y1", "zed", 1))));

    @Test void theNormalFoldersViewHoldsOnlyItsOwnLanesPaidAccounts() {
        var normal = new LaneView(master, CcaccSettings::new, l -> l.paid() && l.configDir() == null);
        assertEquals(List.of("U1", "U2"), normal.credentials().stream().map(c -> c.id()).toList(), "no free account and no other organisation's");
    }

    @Test void anotherLanesViewHoldsOnlyItsAccountsAndFollowsTheMasterList() {
        var zed = new LaneView(master, CcaccSettings::new, l -> l.id().equals("zed"));
        assertEquals(List.of("Y1"), zed.credentials().stream().map(c -> c.id()).toList());
        master.credentials().add(OrgLanesTest.acct("Y2", "zed", 1));
        assertEquals(2, zed.credentials().size(), "an account added later shows at once");
    }
}
