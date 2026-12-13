package dev.handsonai.agent;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Function;

/**
 * The command {@code launch-check}: the production checklist of the book, as code. It reads the settings of the whole
 * product, turns each rule of thumb into a {@link LaunchItem}, prints one line for each and ends with one verdict.
 * It needs no model and no database.
 */
public final class LaunchCheck {

    private LaunchCheck() {}

    /** The items, in a fixed order. A setting that cannot be read is one failed "settings" item. */
    public static List<LaunchItem> items(Function<String, String> get) {
        List<LaunchItem> items = new ArrayList<>();
        try {
            GuardSettings guard = GuardSettings.from(get);
            ReleaseSettings release = ReleaseSettings.from(get);
            CostSettings cost = CostSettings.from(get);
            ObsSettings obs = ObsSettings.from(get);
            TenantLimits limits = TenantLimits.from(get);
            items.add(new LaunchItem("guard blocks", true, guard.mode().equals("block"), "set GUARD_MODE=block"));
            items.add(new LaunchItem("tenants listed", true, !guard.tenants().isEmpty(), "name the tenants in GUARD_TENANTS"));
            items.add(new LaunchItem("release gate strict", true, release.maxRegressions() == 0, "set RELEASE_MAX_REGRESSIONS=0"));
            items.add(new LaunchItem("enough eval cases", false, release.minCases() >= 10, "set RELEASE_MIN_CASES to 10 or more"));
            items.add(new LaunchItem("daily budget", false, limits.dailyTokens() > 0 || !limits.overrides().isEmpty(),
                    "set TENANT_DAILY_TOKENS or TENANT_DAILY_TOKENS_OVERRIDES"));
            items.add(new LaunchItem("answer cache", false, cost.cache(), "set COST_CACHE=on"));
            items.add(new LaunchItem("prices known", false, obs.rates().inPer1k() > 0 || obs.rates().outPer1k() > 0,
                    "set OBS_PRICE_IN_PER_1K and OBS_PRICE_OUT_PER_1K"));
        } catch (IllegalArgumentException e) {
            items.add(new LaunchItem("settings load", true, false, e.getMessage()));
        }
        return items;
    }

    /**
     * THE LAB. One verdict for the whole list, by four rules in this order:
     * 1. An empty list is "NOT READY: nothing was checked".
     * 2. If any item with must=true is not ok: "NOT READY: N must-fix" (N = how many such items).
     * 3. Else if any item is not ok: "READY WITH GAPS: N to improve" (N = how many).
     * 4. Else "READY".
     */
    public static String verdict(List<LaunchItem> items) {
        if (items.isEmpty()) {
            return "NOT READY: nothing was checked";
        }
        long mustFails = items.stream().filter(i -> i.must() && !i.ok()).count();
        if (mustFails > 0) {
            return "NOT READY: " + mustFails + " must-fix";
        }
        long gaps = items.stream().filter(i -> !i.ok()).count();
        if (gaps > 0) {
            return "READY WITH GAPS: " + gaps + " to improve";
        }
        return "READY";
    }

    /** The text of the command: one line for each item, then the verdict. */
    public static String render(List<LaunchItem> items) {
        StringBuilder sb = new StringBuilder();
        for (LaunchItem i : items) {
            sb.append(String.format("%-5s %-6s %-20s %s%n", i.ok() ? "ok" : (i.must() ? "FAIL" : "gap"),
                    i.must() ? "must" : "should", i.name(), i.ok() ? "" : i.advice()).stripTrailing().replace("\r", "")).append('\n');
        }
        sb.append("VERDICT: ").append(verdict(items)).append('\n');
        return sb.toString();
    }
}
