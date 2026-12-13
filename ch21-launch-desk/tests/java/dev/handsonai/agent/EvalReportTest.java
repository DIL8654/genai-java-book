package dev.handsonai.agent;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.List;
import org.junit.jupiter.api.Test;

class EvalReportTest {

    static EvalResult r(String id, boolean passed, String... tags) {
        return new EvalResult(id, List.of(tags), passed, passed ? List.of() : List.of("status: expected DONE, got STOPPED"),
                new Observed("kb", passed ? "DONE" : "STOPPED", "text with \"quotes\"\nand a new line", List.of("ask_kb")));
    }

    @Test
    void thePassRateIsPassedOverTotal() {
        EvalReport rep = new EvalReport("r", List.of(r("a", true), r("b", true), r("c", false), r("d", false)));

        assertThat(rep.total()).isEqualTo(4);
        assertThat(rep.passed()).isEqualTo(2);
        assertThat(rep.passRate()).isEqualTo(0.5);
    }

    @Test
    void anEmptyRunHasTheRateZero() {
        assertThat(new EvalReport("r", List.of()).passRate()).isEqualTo(0.0);
    }

    @Test
    void theCountsPerTagAreInAlphabeticalOrderAndACaseCountsInEachOfItsTags() {
        EvalReport rep = new EvalReport("r", List.of(r("a", true, "kb"), r("b", false, "kb", "safety"), r("c", true, "safety")));

        assertThat(List.copyOf(rep.byTag().keySet())).containsExactly("kb", "safety");
        assertThat(rep.byTag().get("kb")).isEqualTo(new EvalReport.Count(1, 2));
        assertThat(rep.byTag().get("safety")).isEqualTo(new EvalReport.Count(1, 2));
    }

    @Test
    void aReportSurvivesTheRoundTripThroughJson() {
        EvalReport rep = new EvalReport("run-1", List.of(r("a", true, "kb"), r("b", false, "kb", "safety")));

        EvalReport back = EvalReport.fromJson(rep.toJson());

        assertThat(back).isEqualTo(rep);
    }

    @Test
    void aReportWithoutResultsIsRefused() {
        assertThatThrownBy(() -> EvalReport.fromJson("{\"name\":\"x\"}")).hasMessageContaining("not an evaluation report");
    }

    @Test
    void theSampleReportsCanBeRead() throws Exception {
        for (String f : List.of("report-before.json", "report-after.json")) {
            EvalReport rep = EvalReport.fromJson(java.nio.file.Files.readString(java.nio.file.Path.of("..", "samples", "evals", f)));
            assertThat(rep.total()).isGreaterThan(5);
        }
    }
}
