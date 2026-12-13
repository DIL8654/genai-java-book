package dev.handsonai.agent;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

class HealthTest {

    static final Health.Thresholds LIMITS = new Health.Thresholds(0.10, 5000, 6, 0.05, 5);

    /** A run with this status and time and this many model calls, the first {@code failed} of them failed. */
    static Trace run(String status, long millis, int calls, int failed) {
        List<Span> spans = new ArrayList<>();
        spans.add(new Span(0, -1, "run", "acme", 0, millis, "ok", Map.of()));
        for (int i = 0; i < calls; i++) {
            spans.add(new Span(i + 1, 0, "model", "chat", 0, 1, i < failed ? "error" : "ok", Map.of()));
        }
        return new Trace("t" + System.nanoTime() + status + millis + calls + failed, "acme", "q", "kb", status, 0, millis, spans);
    }

    static List<Trace> many(int n, String status, long millis, int calls) {
        List<Trace> out = new ArrayList<>();
        for (int i = 0; i < n; i++) {
            out.add(run(status, millis, calls, 0));
        }
        return out;
    }

    @Test
    void thePercentileIsTheNearestRank() {
        List<Long> v = List.of(50L, 20L, 15L, 40L, 35L);

        assertThat(Health.percentile(v, 30)).isEqualTo(20L);
        assertThat(Health.percentile(v, 40)).isEqualTo(20L);
        assertThat(Health.percentile(v, 50)).isEqualTo(35L);
        assertThat(Health.percentile(v, 100)).isEqualTo(50L);
        assertThat(Health.percentile(v, 1)).isEqualTo(15L);
    }

    @Test
    void thePercentileOfNothingIsZero() {
        assertThat(Health.percentile(List.of(), 95)).isEqualTo(0L);
    }

    @Test
    void theNinetyFifthPercentileOfTwentyRunsIsTheNineteenthSlowest() {
        List<Long> v = new ArrayList<>();
        for (long i = 1; i <= 20; i++) {
            v.add(i * 100);
        }

        assertThat(Health.percentile(v, 95)).isEqualTo(1900L);
    }

    @Test
    void aHealthySystemHasNoAlerts() {
        Health.Result r = Health.check(many(10, "DONE", 1000, 3), LIMITS);

        assertThat(r.enough()).isTrue();
        assertThat(r.alerts()).isEmpty();
        assertThat(r.badRate()).isEqualTo(0.0);
        assertThat(r.avgModelCalls()).isEqualTo(3.0);
    }

    @Test
    void tooFewRunsGiveNoVerdictEvenWhenEveryRunFailed() {
        Health.Result r = Health.check(many(4, "FAILED", 1000, 3), LIMITS);

        assertThat(r.enough()).isFalse();
        assertThat(r.alerts()).isEmpty();
        assertThat(r.runs()).isEqualTo(4);
    }

    @Test
    void noRunsAreNotEnoughAndNotAnError() {
        Health.Result r = Health.check(List.of(), LIMITS);

        assertThat(r.runs()).isEqualTo(0);
        assertThat(r.enough()).isFalse();
    }

    @Test
    void tooManyBadRunsRaiseAnAlert() {
        List<Trace> runs = many(8, "DONE", 1000, 3);
        runs.addAll(many(2, "OVER_BUDGET", 1000, 3));

        Health.Result r = Health.check(runs, LIMITS);

        assertThat(r.badRate()).isEqualTo(0.2);
        assertThat(r.alerts()).hasSize(1);
        assertThat(r.alerts().get(0)).isEqualTo("bad runs: 20% of runs, above the limit of 10%");
    }

    @Test
    void aStoppedRunAndARefusedRunAreNotBad() {
        List<Trace> runs = many(5, "STOPPED", 1000, 3);
        runs.addAll(many(5, "REFUSED", 1000, 1));

        assertThat(Health.check(runs, LIMITS).badRate()).isEqualTo(0.0);
    }

    @Test
    void aRateExactlyAtTheLimitIsNotAnAlert() {
        List<Trace> runs = many(9, "DONE", 1000, 3);
        runs.addAll(many(1, "FAILED", 1000, 3));

        assertThat(Health.check(runs, LIMITS).alerts()).isEmpty();
    }

    @Test
    void slowRunsRaiseAnAlertOnTheNinetyFifthPercentile() {
        List<Trace> runs = many(18, "DONE", 1000, 3);
        runs.addAll(many(2, "DONE", 9000, 3));

        Health.Result r = Health.check(runs, LIMITS);

        assertThat(r.p95Millis()).isEqualTo(9000L);
        assertThat(r.alerts()).containsExactly("slow runs: 95 of 100 runs finish within 9000 ms, above the limit of 5000 ms");
    }

    @Test
    void manyModelCallsPerRunRaiseAnAlert() {
        Health.Result r = Health.check(many(10, "DONE", 1000, 9), LIMITS);

        assertThat(r.alerts()).containsExactly("many model calls: 9.0 per run on average, above the limit of 6.0");
    }

    @Test
    void failedModelCallsRaiseAnAlertEvenWhenTheRetriesMadeTheRunsPass() {
        List<Trace> runs = new ArrayList<>();
        for (int i = 0; i < 10; i++) {
            runs.add(run("DONE", 1000, 4, 1));
        }

        Health.Result r = Health.check(runs, LIMITS);

        assertThat(r.badRate()).isEqualTo(0.0);
        assertThat(r.modelFailRate()).isEqualTo(0.25);
        assertThat(r.alerts()).containsExactly("model call failures: 25% of calls, above the limit of 5%");
    }

    @Test
    void theTextShowsTheWindowBeforeNextToTheWindowNow() {
        Health.Result before = Health.check(many(10, "DONE", 1000, 3), LIMITS);
        List<Trace> bad = many(7, "DONE", 1000, 3);
        bad.addAll(many(3, "FAILED", 1000, 3));
        Health.Result now = Health.check(bad, LIMITS);

        String text = Health.render(now, before, LIMITS);

        assertThat(text).contains(String.format("%-24s %10s %10s %10s", "bad runs", "0%", "30%", "10%"));
        assertThat(text).contains("ALERT  bad runs: 30% of runs, above the limit of 10%");
    }

    @Test
    void theTextSaysSoWhenThereAreTooFewRunsOrNothingIsWrong() {
        assertThat(Health.render(Health.check(many(3, "DONE", 100, 1), LIMITS), null, LIMITS)).contains("Too few runs to judge: 3 (need at least 5).");
        assertThat(Health.render(Health.check(many(6, "DONE", 100, 1), LIMITS), null, LIMITS)).contains("OK: nothing is above its limit.");
    }
}
