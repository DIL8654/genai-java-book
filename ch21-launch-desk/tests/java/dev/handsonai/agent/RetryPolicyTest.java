package dev.handsonai.agent;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

class RetryPolicyTest {

    private final RetryPolicy policy = new RetryPolicy(5, 100, 1000);

    @Test
    void noAnswerAtAllCanGoAway() {
        assertThat(RetryPolicy.isTransient(0)).isTrue();
    }

    @Test
    void timeoutAndTooManyRequestsCanGoAway() {
        assertThat(RetryPolicy.isTransient(408)).isTrue();
        assertThat(RetryPolicy.isTransient(429)).isTrue();
    }

    @Test
    void everyServerErrorCanGoAway() {
        assertThat(RetryPolicy.isTransient(500)).isTrue();
        assertThat(RetryPolicy.isTransient(503)).isTrue();
        assertThat(RetryPolicy.isTransient(599)).isTrue();
    }

    @Test
    void aMistakeOfOursWillRepeat() {
        assertThat(RetryPolicy.isTransient(400)).isFalse();
        assertThat(RetryPolicy.isTransient(401)).isFalse();
        assertThat(RetryPolicy.isTransient(403)).isFalse();
        assertThat(RetryPolicy.isTransient(404)).isFalse();
        assertThat(RetryPolicy.isTransient(422)).isFalse();
    }

    @Test
    void theEdgesOfTheRangesAreExact() {
        assertThat(RetryPolicy.isTransient(499)).isFalse();
        assertThat(RetryPolicy.isTransient(600)).isFalse();
        assertThat(RetryPolicy.isTransient(200)).isFalse();
    }

    @Test
    void aFailureWeCannotNameIsNotRetried() {
        assertThat(RetryPolicy.isTransient(-1)).isFalse();
    }

    @Test
    void theWaitDoublesEachTime() {
        assertThat(policy.delayMillis(1)).isEqualTo(100L);
        assertThat(policy.delayMillis(2)).isEqualTo(200L);
        assertThat(policy.delayMillis(3)).isEqualTo(400L);
        assertThat(policy.delayMillis(4)).isEqualTo(800L);
    }

    @Test
    void theWaitNeverGoesAboveTheCap() {
        assertThat(policy.delayMillis(5)).isEqualTo(1000L);
        assertThat(policy.delayMillis(6)).isEqualTo(1000L);
    }

    @Test
    void aHugeAttemptNumberDoesNotOverflow() {
        assertThat(policy.delayMillis(100)).isEqualTo(1000L);
        assertThat(policy.delayMillis(Integer.MAX_VALUE)).isEqualTo(1000L);
    }

    @Test
    void aCapBelowTheBaseWins() {
        assertThat(new RetryPolicy(3, 500, 200).delayMillis(1)).isEqualTo(200L);
    }

    @Test
    void thereIsNoWaitBeforeTheFirstCall() {
        assertThat(policy.delayMillis(0)).isEqualTo(0L);
        assertThat(policy.delayMillis(-3)).isEqualTo(0L);
    }
}
