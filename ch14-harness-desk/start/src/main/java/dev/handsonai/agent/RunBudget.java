package dev.handsonai.agent;

import java.util.List;
import java.util.function.LongSupplier;

/**
 * What ONE run may spend: model calls, characters sent to the model, and time. The agent loop has a step limit, but a
 * team makes many loops, and one question can quietly cost ten times what you expect. A budget is the limit for the whole
 * run, not for one part of it. {@link #charge} is called before every model call. If the call would go over a limit, it
 * throws and the call is not made.
 */
public final class RunBudget {

    private final int maxCalls;
    private final long maxChars;
    private final long maxMillis;
    private final LongSupplier clock;
    private final long startedAt;
    private int calls;
    private long chars;

    /** @param clock milliseconds, from any starting point; tests give a fake one */
    public RunBudget(int maxCalls, long maxChars, long maxMillis, LongSupplier clock) {
        this.maxCalls = maxCalls;
        this.maxChars = maxChars;
        this.maxMillis = maxMillis;
        this.clock = clock;
        this.startedAt = clock.getAsLong();
    }

    public static RunBudget of(int maxCalls, long maxChars, long maxMillis) {
        return new RunBudget(maxCalls, maxChars, maxMillis, System::currentTimeMillis);
    }

    /** Records one model call with these messages, or throws {@link BudgetExceededException} and records nothing. */
    public synchronized void charge(List<Turn> messages) {
        if (clock.getAsLong() - startedAt > maxMillis) {
            throw new BudgetExceededException("the run took longer than " + maxMillis + " ms");
        }
        if (calls + 1 > maxCalls) {
            throw new BudgetExceededException("the run made more than " + maxCalls + " model calls");
        }
        long size = 0;
        for (Turn t : messages) {
            size += t.text().length();
        }
        if (chars + size > maxChars) {
            throw new BudgetExceededException("the run sent more than " + maxChars + " characters to the model");
        }
        calls++;
        chars += size;
    }

    public synchronized int calls() {
        return calls;
    }

    public synchronized long chars() {
        return chars;
    }
}
