package ccsuite.base.usage;

import lombok.Data;
import lombok.experimental.Accessors;

import java.util.Collection;

/**
 * All accounts as one: the average 5-hour and weekly usage, the average share of each window already gone,
 * and the rate (usage over time gone: 100% spends the window exactly as it passes, above is faster).
 * Every account counts the same unless its row carries a fifth number, its weight (the plan size: Pro 1, Max 5, Ultra 20), and then it counts that many times.
 * An account without data for a window is left out of that window's averages only.
 */
@Data
@Accessors(fluent = true, chain = true)
public class Consolidated {

    /** How many accounts had data for the 5-hour and for the weekly window. */
    int fiveHourAccounts, weekAccounts;
    /** Averages in percent, 0 when no account had data. */
    double fiveHourUsage, fiveHourTime, weekUsage, weekTime;

    /** One row per account: {5h usage, 5h time gone, weekly usage, weekly time gone} in percent, NaN where unknown, and optionally the weight. */
    public static Consolidated of(Collection<double[]> rows) {
        var c = new Consolidated();
        double u5 = 0, t5 = 0, uw = 0, tw = 0, w5 = 0, ww = 0;
        for (var r : rows) {
            var w = r.length > 4 && r[4] > 0 ? r[4] : 1;
            if (!Double.isNaN(r[0]) && !Double.isNaN(r[1])) { u5 += w * r[0]; t5 += w * r[1]; w5 += w; c.fiveHourAccounts++; }
            if (!Double.isNaN(r[2]) && !Double.isNaN(r[3])) { uw += w * r[2]; tw += w * r[3]; ww += w; c.weekAccounts++; }
        }
        if (c.fiveHourAccounts > 0) { c.fiveHourUsage = u5 / w5; c.fiveHourTime = t5 / w5; }
        if (c.weekAccounts > 0) { c.weekUsage = uw / ww; c.weekTime = tw / ww; }
        return c;
    }

    public double fiveHourRate() { return fiveHourTime > 0 ? fiveHourUsage / fiveHourTime * 100 : 0; }

    public double weekRate() { return weekTime > 0 ? weekUsage / weekTime * 100 : 0; }

    public boolean hasWeek() { return weekAccounts > 0; }

    public boolean hasFiveHour() { return fiveHourAccounts > 0; }
}
