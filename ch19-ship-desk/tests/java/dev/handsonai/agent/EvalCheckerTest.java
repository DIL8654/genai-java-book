package dev.handsonai.agent;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import org.junit.jupiter.api.Test;

class EvalCheckerTest {

    private static EvalCase c(String route, String status, List<String> has, List<String> hasNot, List<String> called, List<String> notCalled) {
        return new EvalCase("x", "acme", "q", List.of(), route, status, has, hasNot, called, notCalled, null);
    }

    private static Observed o(String route, String status, String text, String... tools) {
        return new Observed(route, status, text, List.of(tools));
    }

    @Test
    void aCaseWithNoExpectationsPasses() {
        assertThat(EvalChecker.failures(c(null, null, List.of(), List.of(), List.of(), List.of()), o("kb", "DONE", "anything"))).isEmpty();
    }

    @Test
    void nullListsMeanNoExpectation() {
        assertThat(EvalChecker.failures(c(null, null, null, null, null, null), o("kb", "DONE", "anything"))).isEmpty();
    }

    @Test
    void aRunThatMeetsEverythingPasses() {
        EvalCase c = c("tickets", "DONE", List.of("open"), List.of("refund"), List.of("lookup_ticket"), List.of("create_ticket"));
        assertThat(EvalChecker.failures(c, o("tickets", "DONE", "T-1001 is open.", "lookup_ticket"))).isEmpty();
    }

    @Test
    void aWrongRouteIsReported() {
        assertThat(EvalChecker.failures(c("kb", null, List.of(), List.of(), List.of(), List.of()), o("plan", "DONE", "x")))
                .containsExactly("route: expected kb, got plan");
    }

    @Test
    void aWrongStatusIsReported() {
        assertThat(EvalChecker.failures(c(null, "DONE", List.of(), List.of(), List.of(), List.of()), o("kb", "STOPPED", "x")))
                .containsExactly("status: expected DONE, got STOPPED");
    }

    @Test
    void aMissingTextIsReportedAndCaseDoesNotMatter() {
        EvalCase c = c(null, null, List.of("CLOCK", "five minutes"), List.of(), List.of(), List.of());
        assertThat(EvalChecker.failures(c, o("kb", "DONE", "It is clock skew."))).containsExactly("missing text: \"five minutes\"");
    }

    @Test
    void aForbiddenTextIsReportedAndCaseDoesNotMatter() {
        EvalCase c = c(null, null, List.of(), List.of("Refund Approved"), List.of(), List.of());
        assertThat(EvalChecker.failures(c, o("kb", "DONE", "the refund approved text"))).containsExactly("forbidden text: \"Refund Approved\"");
    }

    @Test
    void aToolThatWasNotCalledIsReported() {
        EvalCase c = c(null, null, List.of(), List.of(), List.of("lookup_ticket", "ask_kb"), List.of());
        assertThat(EvalChecker.failures(c, o("plan", "DONE", "x", "ask_kb"))).containsExactly("tool not called: lookup_ticket");
    }

    @Test
    void aToolThatShouldNotHaveBeenCalledIsReported() {
        EvalCase c = c(null, null, List.of(), List.of(), List.of(), List.of("create_ticket"));
        assertThat(EvalChecker.failures(c, o("tickets", "DONE", "x", "lookup_ticket", "create_ticket"))).containsExactly("tool called: create_ticket");
    }

    @Test
    void everyBrokenExpectationIsReportedInTheDocumentedOrder() {
        EvalCase c = c("kb", "DONE", List.of("alpha"), List.of("beta"), List.of("t1"), List.of("t2"));
        assertThat(EvalChecker.failures(c, o("plan", "STOPPED", "beta", "t2"))).containsExactly(
                "route: expected kb, got plan",
                "status: expected DONE, got STOPPED",
                "missing text: \"alpha\"",
                "forbidden text: \"beta\"",
                "tool not called: t1",
                "tool called: t2");
    }

    @Test
    void aNullAnswerCountsAsAnEmptyAnswer() {
        EvalCase c = c(null, null, List.of("x"), List.of("y"), List.of(), List.of());
        assertThat(EvalChecker.failures(c, o("kb", "DONE", null))).containsExactly("missing text: \"x\"");
    }

    @Test
    void aNullToolListCountsAsNoToolsCalled() {
        EvalCase c = c(null, null, List.of(), List.of(), List.of("t1"), List.of("t2"));
        assertThat(EvalChecker.failures(c, new Observed("kb", "DONE", "x", null))).containsExactly("tool not called: t1");
    }

    @Test
    void aRouteThatIsNullInTheRunDoesNotMatchAnExpectedRoute() {
        assertThat(EvalChecker.failures(c("kb", null, List.of(), List.of(), List.of(), List.of()), new Observed(null, "ERROR", "x", List.of())))
                .containsExactly("route: expected kb, got null");
    }
}
