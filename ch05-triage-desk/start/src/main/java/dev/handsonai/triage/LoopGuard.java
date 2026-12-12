package dev.handsonai.triage;

/** Counts the steps of a tool loop and stops it. A loop without a limit is a bill without a limit. */
public final class LoopGuard {

    private final int maxSteps;
    private int steps;

    public LoopGuard(int maxSteps) {
        this.maxSteps = maxSteps;
    }

    /** Call once per step. Throws on the step after the last allowed one. */
    public void next() {
        steps++;
        if (steps > maxSteps) {
            throw new StepLimitException(maxSteps);
        }
    }

    public int steps() {
        return steps;
    }

    public static final class StepLimitException extends RuntimeException {
        public StepLimitException(int max) {
            super("Stopped after " + max + " tool steps. The model kept asking for more.");
        }
    }
}
