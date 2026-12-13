package dev.handsonai.agent;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

class TenantBillTest {

    static final LocalDate D = LocalDate.of(2026, 12, 11);
    static final Usage.Rates RATES = new Usage.Rates(1.0, 2.0);

    static Trace limited(String tenant, long start) {
        return new Trace("l" + start, tenant, "q", "rate", "LIMITED", start, start,
                List.of(new Span(0, -1, "limit", "rate", start, start, "ok", Map.of("reason", "too fast"))));
    }

    @Test
    void oneLinePerTenantWithRunsTokensShareLimitAndCost() {
        long t = TenantGateTest.NOON;
        List<Trace> traces = List.of(TenantGateTest.run("acme", t, 1000, 500), TenantGateTest.run("acme", t + 100, 1000, 500),
                TenantGateTest.run("globex", t, 1000, 0));
        TenantLimits l = TenantGateTest.limits(30, 5, 10_000, "acme=20000");

        String[] lines = TenantBill.render(traces, D, l, RATES).split("\n");

        assertThat(lines[0]).contains("tenant").contains("limited").contains("share");
        assertThat(lines[1].replaceAll("\\s+", " ")).isEqualTo("acme 2 0 3000 75% 20000 4.0000");
        assertThat(lines[2].replaceAll("\\s+", " ")).isEqualTo("globex 1 0 1000 25% 10000 1.0000");
        assertThat(lines[3].replaceAll("\\s+", " ")).isEqualTo("TOTAL 3 0 4000 100% 5.0000");
    }

    @Test
    void runsThatTheLimitsStoppedAreCountedApartAndNotAsRuns() {
        long t = TenantGateTest.NOON;
        List<Trace> traces = List.of(TenantGateTest.run("acme", t, 10, 0), limited("acme", t + 1), limited("acme", t + 2));
        String line = TenantBill.render(traces, D, TenantLimits.defaults(), RATES).split("\n")[1].replaceAll("\\s+", " ");
        assertThat(line).startsWith("acme 1 2 10 100% - ");
    }

    @Test
    void onlyTheDayAskedForIsShown() {
        long other = TenantGateTest.DAY - 1000;
        String text = TenantBill.render(List.of(TenantGateTest.run("acme", other, 10, 0)), D, TenantLimits.defaults(), RATES);
        assertThat(text.contains("acme")).isFalse();
        assertThat(text).contains("TOTAL");
    }

    @Test
    void aTenantWithALimitAndNoRunsStillShowsItsLimit() {
        String text = TenantBill.render(List.of(), D, TenantGateTest.limits(30, 5, 0, "initech=500"), RATES);
        assertThat(text.split("\n")[1].replaceAll("\\s+", " ")).startsWith("initech 0 0 0 - 500 ");
    }
}
