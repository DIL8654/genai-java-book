package dev.handsonai.agent;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

class LoopGuardTest {

    private static final AgentSettings SETTINGS = new AgentSettings(4, 2, 1500);

    private static StepRecord step(int n, String tool, String id) {
        return new StepRecord(n, "tool", "raw", tool, Map.of("id", id), "result");
    }

    private static Action.CallTool call(String tool, String id) {
        return new Action.CallTool(tool, Map.of("id", id));
    }

    @Test
    void aFinalAnswerIsAlwaysAllowed() {
        List<StepRecord> done = List.of(step(1, "a", "1"), step(2, "a", "2"), step(3, "a", "3"), step(4, "a", "4"));

        assertThat(LoopGuard.check(done, new Action.Finish("done"), SETTINGS)).isEqualTo(LoopGuard.Stop.NONE);
    }

    @Test
    void aNewCallIsAllowedWhileUnderTheLimits() {
        List<StepRecord> done = List.of(step(1, "lookup", "1"));

        assertThat(LoopGuard.check(done, call("lookup", "2"), SETTINGS)).isEqualTo(LoopGuard.Stop.NONE);
    }

    @Test
    void stopsWhenTheStepLimitIsReached() {
        List<StepRecord> done = List.of(step(1, "a", "1"), step(2, "b", "2"), step(3, "c", "3"), step(4, "d", "4"));

        assertThat(LoopGuard.check(done, call("e", "5"), SETTINGS)).isEqualTo(LoopGuard.Stop.MAX_STEPS);
    }

    @Test
    void stopsWhenTheSameCallWasAlreadyMadeTheAllowedNumberOfTimes() {
        List<StepRecord> done = List.of(step(1, "lookup", "1"), step(2, "lookup", "1"));

        assertThat(LoopGuard.check(done, call("lookup", "1"), SETTINGS)).isEqualTo(LoopGuard.Stop.REPEATED);
    }

    @Test
    void theSameToolWithOtherArgumentsIsNotARepeat() {
        List<StepRecord> done = List.of(step(1, "lookup", "1"), step(2, "lookup", "1"));

        assertThat(LoopGuard.check(done, call("lookup", "2"), SETTINGS)).isEqualTo(LoopGuard.Stop.NONE);
    }

    @Test
    void whenBothLimitsApplyTheStepLimitIsReported() {
        List<StepRecord> done = new ArrayList<>(List.of(step(1, "x", "1"), step(2, "x", "1"), step(3, "x", "1"), step(4, "x", "1")));

        assertThat(LoopGuard.check(done, call("x", "1"), SETTINGS)).isEqualTo(LoopGuard.Stop.MAX_STEPS);
    }

    @Test
    void anInvalidReplyIsNotARepeatButStillUsesAStep() {
        List<StepRecord> done = List.of(step(1, "a", "1"));

        assertThat(LoopGuard.check(done, new Action.Invalid("bad"), SETTINGS)).isEqualTo(LoopGuard.Stop.NONE);
        List<StepRecord> full = List.of(step(1, "a", "1"), step(2, "a", "2"), step(3, "a", "3"), step(4, "a", "4"));
        assertThat(LoopGuard.check(full, new Action.Invalid("bad"), SETTINGS)).isEqualTo(LoopGuard.Stop.MAX_STEPS);
    }
}
