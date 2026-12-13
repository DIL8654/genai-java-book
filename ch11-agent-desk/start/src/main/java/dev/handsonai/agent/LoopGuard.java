package dev.handsonai.agent;

import java.util.List;

/**
 * The stop rules of the loop. Called before each tool runs.
 * Rules, in order:
 *   1. A final answer is always allowed (NONE).
 *   2. If {@code settings.maxSteps()} steps are already done, stop: MAX_STEPS.
 *   3. If the same tool was already called with the same arguments {@code settings.maxRepeats()} times, stop: REPEATED.
 *   4. Otherwise NONE.
 */
public final class LoopGuard {

    public enum Stop { NONE, MAX_STEPS, REPEATED }

    private LoopGuard() {}

    /**
     * Decides whether the next action may run.
     *
     * @param done the steps already recorded (every kind counts towards the step limit)
     * @param next what the model asked for now
     */
    public static Stop check(List<StepRecord> done, Action next, AgentSettings settings) {
        // LAB: write the rules from the comment above. This stub never stops anything.
        return Stop.NONE;
    }
}
