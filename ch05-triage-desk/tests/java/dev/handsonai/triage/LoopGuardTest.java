package dev.handsonai.triage;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import org.junit.jupiter.api.Test;

class LoopGuardTest {

    @Test
    void allowsExactlyTheMaximumNumberOfSteps() {
        LoopGuard guard = new LoopGuard(3);

        guard.next();
        guard.next();
        guard.next();

        assertThat(guard.steps()).isEqualTo(3);
    }

    @Test
    void stopsOnTheStepAfterTheLimit() {
        LoopGuard guard = new LoopGuard(2);
        guard.next();
        guard.next();

        assertThatThrownBy(guard::next)
                .isInstanceOf(LoopGuard.StepLimitException.class)
                .hasMessageContaining("Stopped after 2 tool steps");
    }
}
