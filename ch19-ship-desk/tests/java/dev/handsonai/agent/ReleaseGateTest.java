package dev.handsonai.agent;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.Test;

/** The lab of chapter 19. In the start project these fail until ReleaseGate.decide is written. */
class ReleaseGateTest {

    static EvalReport report(int cases, Set<Integer> failing) {
        List<EvalResult> results = new ArrayList<>();
        for (int i = 1; i <= cases; i++) {
            results.add(new EvalResult("c" + i, List.of(), !failing.contains(i), List.of(), new Observed("kb", "DONE", "", List.of())));
        }
        return new EvalReport("r", results);
    }

    static final ReleaseSettings S = ReleaseSettings.defaults();

    @Test
    void aBetterVersionGoes() {
        ReleaseGate.Decision d = ReleaseGate.decide(report(12, Set.of(3)), report(12, Set.of()), S);
        assertThat(d.go()).isTrue();
        assertThat(d.reasons().isEmpty()).isTrue();
    }

    @Test
    void anEqualVersionGoes() {
        assertThat(ReleaseGate.decide(report(12, Set.of(3)), report(12, Set.of(3)), S).go()).isTrue();
    }

    @Test
    void aRegressionStopsTheRelease() {
        ReleaseGate.Decision d = ReleaseGate.decide(report(12, Set.of()), report(12, Set.of(2, 5)), S);
        assertThat(d.go()).isFalse();
        assertThat(d.reasons().get(0)).isEqualTo("2 regression(s): c2, c5");
    }

    @Test
    void someRegressionsCanBeAllowedByTheSettings() {
        ReleaseSettings s = new ReleaseSettings(1, 0.5, 0.5, 10);
        assertThat(ReleaseGate.decide(report(12, Set.of()), report(12, Set.of(2)), s).go()).isTrue();
        assertThat(ReleaseGate.decide(report(12, Set.of()), report(12, Set.of(2, 3)), s).go()).isFalse();
    }

    @Test
    void aLowPassRateStopsTheRelease() {
        ReleaseSettings s = new ReleaseSettings(99, 0.80, 1.0, 10);
        ReleaseGate.Decision d = ReleaseGate.decide(report(10, Set.of(1, 2, 3)), report(10, Set.of(1, 2, 3)), s);
        assertThat(d.reasons()).containsExactly("pass rate 70% is below the minimum 80%");
    }

    @Test
    void aBigDropStopsTheRelease() {
        ReleaseSettings s = new ReleaseSettings(99, 0.0, 0.05, 10);
        ReleaseGate.Decision d = ReleaseGate.decide(report(20, Set.of()), report(20, Set.of(1, 2, 3)), s);
        assertThat(d.reasons()).containsExactly("pass rate fell by 15 points (limit 5)");
    }

    @Test
    void aDropExactlyAtTheLimitIsAllowed() {
        ReleaseSettings s = new ReleaseSettings(99, 0.0, 0.05, 10);
        assertThat(ReleaseGate.decide(report(20, Set.of()), report(20, Set.of(1)), s).go()).isTrue();
    }

    @Test
    void tooFewCasesProveNothing() {
        ReleaseGate.Decision d = ReleaseGate.decide(report(3, Set.of()), report(3, Set.of()), S);
        assertThat(d.reasons()).containsExactly("too few cases: 3 (need at least 10)");
    }

    @Test
    void deletingACaseIsNotAWayThroughTheGate() {
        EvalReport candidate = report(11, Set.of());
        ReleaseGate.Decision d = ReleaseGate.decide(report(12, Set.of(12)), candidate, S);
        assertThat(d.go()).isFalse();
        assertThat(d.reasons()).containsExactly("cases removed: c12");
    }

    @Test
    void everyReasonIsGivenInTheFixedOrder() {
        ReleaseGate.Decision d = ReleaseGate.decide(report(5, Set.of()), report(4, Set.of(1, 2)), S);
        assertThat(d.reasons()).containsExactly(
                "too few cases: 4 (need at least 10)",
                "cases removed: c5",
                "2 regression(s): c1, c2",
                "pass rate 50% is below the minimum 80%",
                "pass rate fell by 50 points (limit 5)");
    }

    @Test
    void goMeansNoReasonAndNoGoMeansAtLeastOne() {
        ReleaseGate.Decision go = ReleaseGate.decide(report(10, Set.of()), report(10, Set.of()), S);
        ReleaseGate.Decision no = ReleaseGate.decide(report(10, Set.of()), report(10, Set.of(1)), S);
        assertThat(go.go() == go.reasons().isEmpty()).isTrue();
        assertThat(no.go() == no.reasons().isEmpty()).isTrue();
    }

    @Test
    void theSampleFilesGiveGoAndNoGo() throws Exception {
        String good = ReleaseCheckTest.check("candidate-good.json");
        String bad = ReleaseCheckTest.check("candidate-bad.json");
        assertThat(good).contains("RELEASE: GO");
        assertThat(bad).contains("RELEASE: NO-GO");
    }
}
