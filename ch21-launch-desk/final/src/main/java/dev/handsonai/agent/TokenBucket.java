package dev.handsonai.agent;

/**
 * THE LAB OF CHAPTER 20. A token bucket: the usual way to let a customer send bursts and still keep an average rate.
 * The bucket holds up to {@code capacity} tokens and gets {@code refillPerSecond} new tokens each second. Each request takes
 * one token. With no token, the request must wait. The clock is given by the caller (in milliseconds), so a test can control time.
 *
 * <p>Write {@link #refill(long)} and {@link #tryTake(long)}. The rules:
 * <ol>
 *   <li>The bucket starts FULL, at the time of the first call: the first call to {@code refill} sets {@code tokens} to
 *       {@code capacity} and remembers that time in {@code last}.</li>
 *   <li>Later, {@code refill(now)} adds {@code (now - last) * refillPerSecond / 1000} tokens, never above {@code capacity}, and
 *       moves {@code last} to {@code now}.</li>
 *   <li>If the clock goes back ({@code now < last}) nothing is added and {@code last} does not move.</li>
 *   <li>{@code tryTake(now)} first refills. If at least 1 token is there, it takes one and returns true. Otherwise it takes
 *       nothing and returns false.</li>
 * </ol>
 */
public final class TokenBucket {

    private final int capacity;
    private final double refillPerSecond;
    private double tokens;
    private long last;
    private boolean started;

    public TokenBucket(int capacity, double refillPerSecond) {
        if (capacity < 1) {
            throw new IllegalArgumentException("the capacity must be 1 or more, not " + capacity);
        }
        if (!(refillPerSecond > 0)) {
            throw new IllegalArgumentException("the refill rate must be more than 0, not " + refillPerSecond);
        }
        this.capacity = capacity;
        this.refillPerSecond = refillPerSecond;
    }

    synchronized void refill(long nowMillis) {
        if (!started) {
            started = true;
            tokens = capacity;
            last = nowMillis;
            return;
        }
        if (nowMillis < last) {
            return;
        }
        tokens = Math.min(capacity, tokens + (nowMillis - last) * refillPerSecond / 1000.0);
        last = nowMillis;
    }

    public synchronized boolean tryTake(long nowMillis) {
        refill(nowMillis);
        if (tokens >= 1.0) {
            tokens -= 1.0;
            return true;
        }
        return false;
    }

    /** How long until one token is there again: 0 if there is one now. Uses {@link #refill(long)}. */
    public synchronized long retryAfterMillis(long nowMillis) {
        refill(nowMillis);
        if (tokens >= 1.0) {
            return 0;
        }
        return (long) Math.ceil((1.0 - tokens) / refillPerSecond * 1000.0);
    }
}
