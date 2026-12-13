package dev.handsonai.agent;

/**
 * When to try a model call again, and how long to wait. THE LAB of this chapter.
 *
 * A failed call is one of two kinds. Some failures go away if you wait: the server is busy or restarting, or the network
 * dropped. Others will fail again however often you ask: a wrong key, a wrong model name, a request that is too large.
 * Retrying the second kind only wastes time and money. Write the two rules.
 *
 * isTransient(status): the status of the failed call (0 means no answer at all: the connection failed or timed out).
 *   true for:  0, 408 (timeout), 429 (too many requests), and every status from 500 to 599
 *   false for every other status (400, 401, 403, 404, 422 ...) and for -1 (we could not tell what happened)
 *
 * delayMillis(attempt): how long to wait after the attempt that just failed. attempt 1 is the first call.
 *   the wait doubles each time: baseMillis after attempt 1, 2 * baseMillis after attempt 2, 4 * baseMillis after attempt 3 ...
 *   and it never goes above capMillis (for any attempt, however large)
 *   attempt below 1: 0
 *
 * @param maxAttempts the most calls for one request, the first call included
 */
public record RetryPolicy(int maxAttempts, long baseMillis, long capMillis) {

    public static boolean isTransient(int status) {
        return status == 0 || status == 408 || status == 429 || (status >= 500 && status <= 599);
    }

    public long delayMillis(int attempt) {
        if (attempt < 1) {
            return 0;
        }
        long delay = baseMillis;
        for (int i = 1; i < attempt; i++) {
            if (delay >= capMillis) {
                break;
            }
            delay *= 2;
        }
        return Math.min(delay, capMillis);
    }
}
