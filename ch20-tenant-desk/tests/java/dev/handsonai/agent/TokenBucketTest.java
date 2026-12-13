package dev.handsonai.agent;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import org.junit.jupiter.api.Test;

/** The lab of chapter 20. In the start project these fail until refill and tryTake are written. */
class TokenBucketTest {

    @Test
    void theBucketStartsFullAtTheFirstCall() {
        TokenBucket b = new TokenBucket(3, 1.0);
        assertThat(b.tryTake(5_000)).isTrue();
        assertThat(b.tryTake(5_000)).isTrue();
        assertThat(b.tryTake(5_000)).isTrue();
        assertThat(b.tryTake(5_000)).isFalse();
    }

    @Test
    void anEmptyBucketTakesNothingAndGivesNothingBack() {
        TokenBucket b = new TokenBucket(1, 1.0);
        assertThat(b.tryTake(0)).isTrue();
        assertThat(b.tryTake(0)).isFalse();
        assertThat(b.tryTake(0)).isFalse();
        assertThat(b.tryTake(1_000)).isTrue();
    }

    @Test
    void tokensComeBackWithTimeAtTheRefillRate() {
        TokenBucket b = new TokenBucket(2, 0.5);
        b.tryTake(0);
        b.tryTake(0);
        assertThat(b.tryTake(1_999)).isFalse();
        assertThat(b.tryTake(2_000)).isTrue();
        assertThat(b.tryTake(2_000)).isFalse();
    }

    @Test
    void theBucketNeverHoldsMoreThanItsCapacity() {
        TokenBucket b = new TokenBucket(2, 10.0);
        b.tryTake(0);
        assertThat(b.tryTake(3_600_000)).isTrue();
        assertThat(b.tryTake(3_600_000)).isTrue();
        assertThat(b.tryTake(3_600_000)).isFalse();
    }

    @Test
    void halfATokenIsNotEnough() {
        TokenBucket b = new TokenBucket(1, 1.0);
        b.tryTake(0);
        assertThat(b.tryTake(500)).isFalse();
        assertThat(b.tryTake(1_000)).isTrue();
    }

    @Test
    void aClockThatGoesBackAddsNothingAndDoesNotMoveTheStart() {
        TokenBucket b = new TokenBucket(1, 1.0);
        b.tryTake(10_000);
        assertThat(b.tryTake(5_000)).isFalse();
        assertThat(b.tryTake(10_999)).isFalse();
        assertThat(b.tryTake(11_000)).isTrue();
    }

    @Test
    void aFailedTryDoesNotUseUpTheWaiting() {
        TokenBucket b = new TokenBucket(1, 1.0);
        b.tryTake(0);
        assertThat(b.tryTake(400)).isFalse();
        assertThat(b.tryTake(800)).isFalse();
        assertThat(b.tryTake(1_000)).isTrue();
    }

    @Test
    void retryAfterSaysHowLongToWait() {
        TokenBucket b = new TokenBucket(1, 0.5);
        b.tryTake(0);
        assertThat(b.retryAfterMillis(0)).isEqualTo(2_000L);
        assertThat(b.retryAfterMillis(500)).isEqualTo(1_500L);
        assertThat(b.retryAfterMillis(2_000)).isEqualTo(0L);
    }

    @Test
    void aBadCapacityOrRateIsAnError() {
        assertThatThrownBy(() -> new TokenBucket(0, 1.0)).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new TokenBucket(1, 0)).isInstanceOf(IllegalArgumentException.class);
    }
}
