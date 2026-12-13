package dev.handsonai.agent;

import java.io.IOException;
import java.lang.reflect.Method;
import java.util.List;
import java.util.function.LongConsumer;

/**
 * A chat model that tries again when a call fails for a reason that can go away. It never retries a failure that will
 * repeat, and it never retries a budget stop. Put it OUTSIDE the budget, so that every retry is counted as a real call.
 */
public final class RetryingChat implements Chat {

    private final Chat inner;
    private final RetryPolicy policy;
    private final LongConsumer sleeper;

    /** @param sleeper waits this many milliseconds; tests give one that does not wait */
    public RetryingChat(Chat inner, RetryPolicy policy, LongConsumer sleeper) {
        this.inner = inner;
        this.policy = policy;
        this.sleeper = sleeper;
    }

    public RetryingChat(Chat inner, RetryPolicy policy) {
        this(inner, policy, ms -> {
            try {
                Thread.sleep(ms);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            }
        });
    }

    @Override
    public String complete(List<Turn> messages) {
        for (int attempt = 1; ; attempt++) {
            try {
                return inner.complete(messages);
            } catch (BudgetExceededException e) {
                throw e;
            } catch (RuntimeException e) {
                if (attempt >= policy.maxAttempts() || !RetryPolicy.isTransient(statusOf(e))) {
                    throw e;
                }
                sleeper.accept(policy.delayMillis(attempt));
            }
        }
    }

    /**
     * The HTTP status behind a failure: a {@link ModelCallException} says it. A network error has no status (0). Other
     * exceptions are asked for a status by the usual method names, and if there is none we cannot tell (-1), which is not retried.
     */
    static int statusOf(Throwable e) {
        Throwable t = e;
        for (int depth = 0; t != null && depth < 8; depth++, t = t.getCause()) {
            if (t instanceof ModelCallException m) {
                return m.status();
            }
            if (t instanceof IOException) {
                return 0;
            }
            for (String name : new String[] {"statusCode", "getStatusCode", "getRawStatusCode"}) {
                Integer status = statusFrom(t, name);
                if (status != null) {
                    return status;
                }
            }
        }
        return -1;
    }

    private static Integer statusFrom(Throwable t, String method) {
        try {
            Method m = t.getClass().getMethod(method);
            Object value = m.invoke(t);
            if (value instanceof Number n) {
                return n.intValue();
            }
            if (value != null) {
                Object inner = value.getClass().getMethod("value").invoke(value);
                if (inner instanceof Number n) {
                    return n.intValue();
                }
            }
        } catch (ReflectiveOperationException | RuntimeException ignored) {
            // this exception has no such method
        }
        return null;
    }
}
