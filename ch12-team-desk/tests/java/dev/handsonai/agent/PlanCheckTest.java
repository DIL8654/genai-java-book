package dev.handsonai.agent;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.Test;

class PlanCheckTest {

    private static final Set<String> KNOWN = Set.of("kb", "tickets");

    private static Plan plan(String... pairs) {
        java.util.ArrayList<Plan.Step> steps = new java.util.ArrayList<>();
        for (int i = 0; i < pairs.length; i += 2) {
            steps.add(new Plan.Step(pairs[i], pairs[i + 1]));
        }
        return new Plan(steps);
    }

    @Test
    void aGoodPlanHasNoProblems() {
        assertThat(PlanCheck.validate(plan("tickets", "Look up T-1001.", "kb", "Explain its error."), KNOWN, 4)).isEmpty();
    }

    @Test
    void aPlanWithNoStepsIsReported() {
        assertThat(PlanCheck.validate(plan(), KNOWN, 4)).containsExactly("The plan has no steps.");
    }

    @Test
    void aPlanWithTooManyStepsIsReported() {
        List<String> problems = PlanCheck.validate(plan("kb", "a", "kb", "b", "kb", "c"), KNOWN, 2);

        assertThat(problems).containsExactly("The plan has 3 steps; the most allowed is 2.");
    }

    @Test
    void aPlanAtTheLimitIsAccepted() {
        assertThat(PlanCheck.validate(plan("kb", "a", "kb", "b"), KNOWN, 2)).isEmpty();
    }

    @Test
    void anUnknownSpecialistIsReportedWithItsStepNumber() {
        List<String> problems = PlanCheck.validate(plan("kb", "Explain.", "billing", "Refund it."), KNOWN, 4);

        assertThat(problems).containsExactly("Step 2: unknown specialist billing.");
    }

    @Test
    void anEmptyTaskIsReported() {
        List<String> problems = PlanCheck.validate(plan("kb", "   "), KNOWN, 4);

        assertThat(problems).containsExactly("Step 1: the task is empty.");
    }

    @Test
    void aRepeatedStepIsReportedWithTheEarlierStepNumber() {
        List<String> problems = PlanCheck.validate(plan("kb", "Explain SSO-102.", "tickets", "Look up T-1001.", "kb", "Explain SSO-102."), KNOWN, 4);

        assertThat(problems).containsExactly("Step 3 repeats step 1.");
    }

    @Test
    void theSameSpecialistWithAnotherTaskIsNotARepeat() {
        assertThat(PlanCheck.validate(plan("kb", "Explain SSO-102.", "kb", "Explain error 429."), KNOWN, 4)).isEmpty();
    }

    @Test
    void everyProblemIsReportedInOrder() {
        List<String> problems = PlanCheck.validate(plan("billing", "Refund.", "kb", "", "billing", "Refund."), KNOWN, 2);

        assertThat(problems).containsExactly(
                "The plan has 3 steps; the most allowed is 2.",
                "Step 1: unknown specialist billing.",
                "Step 2: the task is empty.",
                "Step 3: unknown specialist billing.",
                "Step 3 repeats step 1.");
    }
}
