package dev.handsonai.agent;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

class LaunchCheckTest {

    private static LaunchItem ok(boolean must) {
        return new LaunchItem("a", must, true, "fix a");
    }

    private static LaunchItem bad(boolean must) {
        return new LaunchItem("b", must, false, "fix b");
    }

    private static List<LaunchItem> items(Map<String, String> m) {
        return LaunchCheck.items(m::get);
    }

    // ---- the lab: verdict ----

    @Test
    void anEmptyListChecksNothing() {
        assertThat(LaunchCheck.verdict(List.of())).isEqualTo("NOT READY: nothing was checked");
    }

    @Test
    void allOkIsReady() {
        assertThat(LaunchCheck.verdict(List.of(ok(true), ok(false)))).isEqualTo("READY");
    }

    @Test
    void aFailedMustStopsTheLaunch() {
        assertThat(LaunchCheck.verdict(List.of(ok(true), bad(true)))).isEqualTo("NOT READY: 1 must-fix");
    }

    @Test
    void mustFailuresAreCountedAndShouldFailuresDoNotChangeThatNumber() {
        assertThat(LaunchCheck.verdict(List.of(bad(true), bad(true), bad(false)))).isEqualTo("NOT READY: 2 must-fix");
    }

    @Test
    void onlyShouldFailuresMeanReadyWithGaps() {
        assertThat(LaunchCheck.verdict(List.of(bad(false), ok(true), bad(false)))).isEqualTo("READY WITH GAPS: 2 to improve");
    }

    @Test
    void aSingleGapIsCountedToo() {
        assertThat(LaunchCheck.verdict(List.of(bad(false)))).isEqualTo("READY WITH GAPS: 1 to improve");
    }

    // ---- the items ----

    @Test
    void theDefaultsAreReadyWithThreeGaps() {
        List<LaunchItem> items = items(Map.of());
        assertThat(items).hasSize(7);
        assertThat(LaunchCheck.verdict(items)).isEqualTo("READY WITH GAPS: 3 to improve");
    }

    @Test
    void aGuardThatOnlyWarnsIsAMustFix() {
        List<LaunchItem> items = items(Map.of("guard.mode", "warn"));
        assertThat(items.get(0).ok()).isFalse();
        assertThat(items.get(0).must()).isTrue();
        assertThat(items.get(0).advice()).isEqualTo("set GUARD_MODE=block");
    }

    @Test
    void aLooseReleaseGateIsAMustFix() {
        assertThat(items(Map.of("release.max-regressions", "2")).get(2).ok()).isFalse();
    }

    @Test
    void everythingSetMeansReady() {
        List<LaunchItem> items = items(Map.of(
                "tenant.daily-tokens", "100000",
                "cost.cache", "on",
                "obs.price-in-per-1k", "0.5",
                "obs.price-out-per-1k", "1.5"));
        assertThat(LaunchCheck.verdict(items)).isEqualTo("READY");
    }

    @Test
    void aBudgetOverrideAloneCountsAsABudget() {
        assertThat(items(Map.of("tenant.daily-tokens-overrides", "acme=1000")).get(4).ok()).isTrue();
    }

    @Test
    void aBadSettingIsOneFailedItemWithItsOwnMessage() {
        List<LaunchItem> items = items(Map.of("guard.mode", "loud"));
        assertThat(items).hasSize(1);
        assertThat(items.get(0).name()).isEqualTo("settings load");
        assertThat(items.get(0).advice()).contains("guard.mode must be block, warn or off");
        assertThat(LaunchCheck.verdict(items)).isEqualTo("NOT READY: 1 must-fix");
    }

    @Test
    void theReportHasOneLineForEachItemAndTheVerdict() {
        String text = LaunchCheck.render(items(Map.of()));
        String[] lines = text.split("\n");
        assertThat(lines).hasSize(8);
        assertThat(lines[0]).startsWith("ok    must   guard blocks");
        assertThat(lines[3]).isEqualTo("ok    should enough eval cases");
        assertThat(lines[4]).startsWith("gap   should daily budget");
        assertThat(lines[4]).contains("set TENANT_DAILY_TOKENS");
        assertThat(lines[7]).isEqualTo("VERDICT: READY WITH GAPS: 3 to improve");
    }
}
