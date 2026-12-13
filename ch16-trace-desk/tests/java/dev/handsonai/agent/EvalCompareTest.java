package dev.handsonai.agent;

import static dev.handsonai.agent.EvalReportTest.r;
import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import org.junit.jupiter.api.Test;

class EvalCompareTest {

    @Test
    void aCaseThatPassedBeforeAndFailsNowIsARegression() {
        EvalCompare.Diff d = EvalCompare.compare(new EvalReport("a", List.of(r("x", true), r("y", true))),
                new EvalReport("b", List.of(r("x", false), r("y", true))));

        assertThat(d.regressions()).containsExactly("x");
        assertThat(d.clean()).isFalse();
    }

    @Test
    void aCaseThatFailedBeforeAndPassesNowIsFixed() {
        EvalCompare.Diff d = EvalCompare.compare(new EvalReport("a", List.of(r("x", false))), new EvalReport("b", List.of(r("x", true))));

        assertThat(d.fixed()).containsExactly("x");
        assertThat(d.regressions()).isEmpty();
        assertThat(d.clean()).isTrue();
    }

    @Test
    void aCaseThatFailsInBothRunsIsNeitherAFixNorARegression() {
        EvalCompare.Diff d = EvalCompare.compare(new EvalReport("a", List.of(r("x", false))), new EvalReport("b", List.of(r("x", false))));

        assertThat(d.fixed()).isEmpty();
        assertThat(d.regressions()).isEmpty();
    }

    @Test
    void casesInOnlyOneRunAreAddedOrRemovedAndNeverRegressions() {
        EvalCompare.Diff d = EvalCompare.compare(new EvalReport("a", List.of(r("old", true))), new EvalReport("b", List.of(r("new", false))));

        assertThat(d.added()).containsExactly("new");
        assertThat(d.removed()).containsExactly("old");
        assertThat(d.regressions()).isEmpty();
    }

    @Test
    void theRatesAreTakenFromTheTwoReports() {
        EvalCompare.Diff d = EvalCompare.compare(new EvalReport("a", List.of(r("x", true), r("y", false))), new EvalReport("b", List.of(r("x", true), r("y", true))));

        assertThat(d.baseRate()).isEqualTo(0.5);
        assertThat(d.candidateRate()).isEqualTo(1.0);
    }

    @Test
    void theTextNamesTheRatesAndTheRegressions() {
        EvalCompare.Diff d = EvalCompare.compare(new EvalReport("a", List.of(r("x", true), r("y", false))), new EvalReport("b", List.of(r("x", false), r("y", true))));

        String text = EvalCompare.render(d);

        assertThat(text).contains("pass rate: 50% -> 50%").contains("regressions (passed before, fail now): x")
                .contains("fixed (failed before, pass now): y").contains("RESULT: 1 regression(s)");
    }

    @Test
    void aCleanComparisonSaysSo() {
        String text = EvalCompare.render(EvalCompare.compare(new EvalReport("a", List.of(r("x", true))), new EvalReport("b", List.of(r("x", true)))));

        assertThat(text).contains("regressions (passed before, fail now): none").contains("RESULT: no regressions");
    }

    @Test
    void theSampleReportsShowOneRegressionAndOneFix() throws Exception {
        java.nio.file.Path dir = java.nio.file.Path.of("..", "samples", "evals");
        EvalCompare.Diff d = EvalCompare.compare(
                EvalReport.fromJson(java.nio.file.Files.readString(dir.resolve("report-before.json"))),
                EvalReport.fromJson(java.nio.file.Files.readString(dir.resolve("report-after.json"))));

        assertThat(d.regressions()).containsExactly("kb-export-limit");
        assertThat(d.fixed()).containsExactly("globex-domain");
        assertThat(d.added()).containsExactly("kb-password-reset");
    }
}
