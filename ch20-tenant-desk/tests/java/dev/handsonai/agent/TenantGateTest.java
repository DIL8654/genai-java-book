package dev.handsonai.agent;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.LocalDate;
import java.time.ZoneId;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

class TenantGateTest {

    static final long DAY = LocalDate.of(2026, 12, 11).atStartOfDay(ZoneId.of("UTC")).toInstant().toEpochMilli();
    static final long NOON = DAY + 12 * 3_600_000L;

    static Trace run(String tenant, long start, long in, long out) {
        Span model = new Span(1, 0, "model", "chat", start, start + 5, "ok", Map.of("tokens_in", String.valueOf(in), "tokens_out", String.valueOf(out)));
        Span tool = new Span(2, 0, "tool", "ask_kb", start, start + 5, "ok", Map.of("tokens_in", "999999"));
        return new Trace("r" + start + tenant, tenant, "q", "kb", "DONE", start, start + 10, List.of(model, tool));
    }

    static TenantLimits limits(int rate, int burst, long daily, String overrides) {
        return new TenantLimits(rate, burst, daily, TenantLimits.from(Map.of("tenant.daily-tokens-overrides", overrides)::get).overrides(), ZoneId.of("UTC"));
    }

    @Test
    void tokensOfOneTenantInOneDayAreSummedFromModelSpansOnly() {
        List<Trace> traces = List.of(run("acme", NOON, 100, 20), run("acme", NOON + 1000, 50, 5), run("globex", NOON, 7, 7));
        assertThat(TenantGate.tokensToday(traces, "acme", NOON, ZoneId.of("UTC"))).isEqualTo(175L);
        assertThat(TenantGate.tokensToday(traces, "globex", NOON, ZoneId.of("UTC"))).isEqualTo(14L);
        assertThat(TenantGate.tokensToday(traces, "nobody", NOON, ZoneId.of("UTC"))).isEqualTo(0L);
    }

    @Test
    void anotherDayDoesNotCountAndTheDayEdgesAreRight() {
        List<Trace> traces = List.of(run("acme", DAY - 1, 100, 0), run("acme", DAY, 10, 0), run("acme", DAY + 86_400_000L - 1, 1, 0), run("acme", DAY + 86_400_000L, 1000, 0));
        assertThat(TenantGate.tokensToday(traces, "acme", NOON, ZoneId.of("UTC"))).isEqualTo(11L);
    }

    @Test
    void theDayDependsOnTheTimeZone() {
        long start = DAY + 23 * 3_600_000L + 30 * 60_000L;
        List<Trace> traces = List.of(run("acme", start, 100, 0));
        assertThat(TenantGate.tokensToday(traces, "acme", NOON, ZoneId.of("UTC"))).isEqualTo(100L);
        assertThat(TenantGate.tokensToday(traces, "acme", NOON, ZoneId.of("Europe/Oslo"))).isEqualTo(0L);
    }

    @Test
    void aTenantUnderItsBudgetMayRun() {
        TenantGate gate = new TenantGate(limits(60, 5, 1000, ""));
        assertThat(gate.check("acme", List.of(run("acme", NOON, 100, 100)), NOON).allowed()).isTrue();
    }

    @Test
    void aTenantAtItsBudgetIsStoppedWithAClearMessage() {
        TenantGate gate = new TenantGate(limits(60, 5, 200, ""));
        TenantGate.Verdict v = gate.check("acme", List.of(run("acme", NOON, 150, 50)), NOON);
        assertThat(v.allowed()).isFalse();
        assertThat(v.kind()).isEqualTo("budget");
        assertThat(v.message()).isEqualTo("tenant acme has used 200 of its 200 tokens today. Try again tomorrow, or ask for a bigger budget.");
    }

    @Test
    void oneTenantsBudgetNeverStopsAnother() {
        TenantGate gate = new TenantGate(limits(60, 5, 200, ""));
        List<Trace> traces = List.of(run("acme", NOON, 500, 500));
        assertThat(gate.check("acme", traces, NOON).allowed()).isFalse();
        assertThat(gate.check("globex", traces, NOON).allowed()).isTrue();
    }

    @Test
    void aTenantOverrideBeatsTheGeneralLimit() {
        TenantGate gate = new TenantGate(limits(60, 5, 100, "acme=1000,globex=0"));
        List<Trace> traces = List.of(run("acme", NOON, 300, 0), run("globex", NOON, 9999, 0), run("initech", NOON, 300, 0));
        assertThat(gate.check("acme", traces, NOON).allowed()).isTrue();
        assertThat(gate.check("globex", traces, NOON).allowed()).isTrue();
        assertThat(gate.check("initech", traces, NOON).allowed()).isFalse();
    }

    @Test
    void aBurstIsAllowedAndThenTheTenantMustWait() {
        TenantGate gate = new TenantGate(limits(6, 3, 0, ""));
        for (int i = 0; i < 3; i++) {
            assertThat(gate.check("acme", List.of(), NOON).allowed()).isTrue();
        }
        TenantGate.Verdict v = gate.check("acme", List.of(), NOON);
        assertThat(v.allowed()).isFalse();
        assertThat(v.kind()).isEqualTo("rate");
        assertThat(v.message()).isEqualTo("tenant acme is sending too fast. Try again in 10 s.");
        assertThat(gate.check("acme", List.of(), NOON + 10_000).allowed()).isTrue();
    }

    @Test
    void aFloodFromOneTenantDoesNotSlowAnother() {
        TenantGate gate = new TenantGate(limits(6, 2, 0, ""));
        for (int i = 0; i < 10; i++) {
            gate.check("acme", List.of(), NOON);
        }
        assertThat(gate.check("acme", List.of(), NOON).allowed()).isFalse();
        assertThat(gate.check("globex", List.of(), NOON).allowed()).isTrue();
        assertThat(gate.check("globex", List.of(), NOON).allowed()).isTrue();
    }

    @Test
    void aStoppedByBudgetRunTakesNoTokenFromTheBucket() {
        TenantGate gate = new TenantGate(limits(6, 1, 10, ""));
        List<Trace> over = List.of(run("acme", NOON, 50, 0));
        assertThat(gate.check("acme", over, NOON).kind()).isEqualTo("budget");
        assertThat(gate.check("acme", List.of(), NOON).allowed()).isTrue();
    }
}
