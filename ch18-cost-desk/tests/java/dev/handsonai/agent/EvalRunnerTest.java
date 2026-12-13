package dev.handsonai.agent;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;

class EvalRunnerTest {

    private static EvalCase c(String id, String reference, List<String> has) {
        return new EvalCase(id, "acme", "q " + id, List.of("kb"), null, "DONE", has, List.of(), List.of(), List.of(), reference);
    }

    private static Observed ok(String text) {
        return new Observed("kb", "DONE", text, List.of());
    }

    @Test
    void everyCaseIsRunAndCheckedInOrder() {
        EvalReport rep = EvalRunner.run("r", List.of(c("a", null, List.of("yes")), c("b", null, List.of("yes"))),
                x -> ok(x.id().equals("a") ? "yes" : "no"), null);

        assertThat(rep.results()).extracting(EvalResult::id).containsExactly("a", "b");
        assertThat(rep.results().get(0).passed()).isTrue();
        assertThat(rep.results().get(1).passed()).isFalse();
        assertThat(rep.results().get(1).failures()).containsExactly("missing text: \"yes\"");
    }

    @Test
    void aSystemThatThrowsFailsThatCaseOnlyAndTheOthersStillRun() {
        EvalReport rep = EvalRunner.run("r", List.of(c("a", null, List.of()), c("b", null, List.of())), x -> {
            if (x.id().equals("a")) {
                throw new IllegalStateException("model down");
            }
            return ok("fine");
        }, null);

        assertThat(rep.results().get(0).passed()).isFalse();
        assertThat(rep.results().get(0).failures()).contains("error: model down");
        assertThat(rep.results().get(0).observed().status()).isEqualTo("ERROR");
        assertThat(rep.results().get(1).passed()).isTrue();
    }

    @Test
    void theResultKeepsTheTagsOfTheCase() {
        EvalReport rep = EvalRunner.run("r", List.of(c("a", null, List.of())), x -> ok("t"), null);

        assertThat(rep.results().get(0).tags()).containsExactly("kb");
    }

    @Test
    void theJudgeIsAskedOnlyForCasesWithAReference() {
        List<String> asked = new ArrayList<>();
        Judge judge = (q, ref, ans) -> {
            asked.add(q);
            return new Judge.Verdict(Judge.Kind.PASS, "");
        };

        EvalRunner.run("r", List.of(c("a", "a good answer", List.of()), c("b", null, List.of())), x -> ok("t"), judge);

        assertThat(asked).containsExactly("q a");
    }

    @Test
    void aJudgeThatSaysFailFailsTheCaseWithItsReason() {
        Judge judge = (q, ref, ans) -> new Judge.Verdict(Judge.Kind.FAIL, "the clock is not mentioned");

        EvalReport rep = EvalRunner.run("r", List.of(c("a", "ref", List.of())), x -> ok("t"), judge);

        assertThat(rep.results().get(0).passed()).isFalse();
        assertThat(rep.results().get(0).failures()).containsExactly("judge: the clock is not mentioned");
    }

    @Test
    void aJudgeThatIsUnsureFailsTheCase() {
        Judge judge = (q, ref, ans) -> new Judge.Verdict(Judge.Kind.UNSURE, "maybe");

        EvalReport rep = EvalRunner.run("r", List.of(c("a", "ref", List.of())), x -> ok("t"), judge);

        assertThat(rep.results().get(0).failures()).containsExactly("judge unsure: maybe");
    }

    @Test
    void aJudgeThatPassesAddsNoFailure() {
        Judge judge = (q, ref, ans) -> new Judge.Verdict(Judge.Kind.PASS, "");

        assertThat(EvalRunner.run("r", List.of(c("a", "ref", List.of())), x -> ok("t"), judge).passed()).isEqualTo(1);
    }

    @Test
    void theJudgeIsNotAskedWhenTheRunFailedWithAnError() {
        List<String> asked = new ArrayList<>();
        Judge judge = (q, ref, ans) -> {
            asked.add(q);
            return new Judge.Verdict(Judge.Kind.PASS, "");
        };

        EvalRunner.run("r", List.of(c("a", "ref", List.of())), x -> {
            throw new IllegalStateException("down");
        }, judge);

        assertThat(asked).isEmpty();
    }

    @Test
    void theTextChecksAndTheJudgeBothCount() {
        Judge judge = (q, ref, ans) -> new Judge.Verdict(Judge.Kind.FAIL, "off topic");

        EvalReport rep = EvalRunner.run("r", List.of(c("a", "ref", List.of("needle"))), x -> ok("hay"), judge);

        assertThat(rep.results().get(0).failures()).containsExactly("missing text: \"needle\"", "judge: off topic");
    }
}
