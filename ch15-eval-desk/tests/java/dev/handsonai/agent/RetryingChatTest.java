package dev.handsonai.agent;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;

class RetryingChatTest {

    private static final List<Turn> HI = List.of(new Turn(Role.USER, "hi"));

    /** Fails with the given exceptions, one per call, then answers "ok". */
    private static final class Flaky implements Chat {
        final List<RuntimeException> failures;
        int calls;

        Flaky(RuntimeException... failures) {
            this.failures = List.of(failures);
        }

        public String complete(List<Turn> messages) {
            if (calls < failures.size()) {
                throw failures.get(calls++);
            }
            calls++;
            return "ok";
        }
    }

    private final List<Long> waits = new ArrayList<>();
    private final RetryPolicy policy = new RetryPolicy(3, 100, 1000);

    private static ModelCallException status(int code) {
        return new ModelCallException(code, "HTTP " + code, null);
    }

    @Test
    void aCallThatWorksIsNotWaitedFor() {
        Flaky flaky = new Flaky();

        assertThat(new RetryingChat(flaky, policy, waits::add).complete(HI)).isEqualTo("ok");

        assertThat(flaky.calls).isEqualTo(1);
        assertThat(waits).isEmpty();
    }

    @Test
    void aFailureThatCanGoAwayIsTriedAgainAfterTheBackoff() {
        Flaky flaky = new Flaky(status(503), status(429));

        assertThat(new RetryingChat(flaky, policy, waits::add).complete(HI)).isEqualTo("ok");

        assertThat(flaky.calls).isEqualTo(3);
        assertThat(waits).containsExactly(100L, 200L);
    }

    @Test
    void afterTheLastAttemptTheLastErrorGoesToTheCaller() {
        Flaky flaky = new Flaky(status(503), status(503), status(502));

        assertThatThrownBy(() -> new RetryingChat(flaky, policy, waits::add).complete(HI))
                .isInstanceOf(ModelCallException.class)
                .hasMessageContaining("502");

        assertThat(flaky.calls).isEqualTo(3);
        assertThat(waits).hasSize(2);
    }

    @Test
    void aFailureThatWillRepeatIsNotTriedAgain() {
        Flaky flaky = new Flaky(status(401));

        assertThatThrownBy(() -> new RetryingChat(flaky, policy, waits::add).complete(HI)).hasMessageContaining("401");

        assertThat(flaky.calls).isEqualTo(1);
        assertThat(waits).isEmpty();
    }

    @Test
    void aFailureWeCannotNameIsNotTriedAgain() {
        Flaky flaky = new Flaky(new IllegalStateException("something odd"));

        assertThatThrownBy(() -> new RetryingChat(flaky, policy, waits::add).complete(HI)).isInstanceOf(IllegalStateException.class);

        assertThat(flaky.calls).isEqualTo(1);
    }

    @Test
    void aNetworkErrorUnderneathCountsAsNoAnswer() {
        Flaky flaky = new Flaky(new RuntimeException("call failed", new IOException("Connection refused")));

        assertThat(new RetryingChat(flaky, policy, waits::add).complete(HI)).isEqualTo("ok");

        assertThat(flaky.calls).isEqualTo(2);
    }

    @Test
    void aBudgetStopIsNeverRetried() {
        Flaky flaky = new Flaky(new BudgetExceededException("the run made more than 3 model calls"));

        assertThatThrownBy(() -> new RetryingChat(flaky, policy, waits::add).complete(HI)).isInstanceOf(BudgetExceededException.class);

        assertThat(flaky.calls).isEqualTo(1);
    }

    /** An exception shaped like a provider's: it has a statusCode() method. */
    static final class ProviderError extends RuntimeException {
        private final int code;

        ProviderError(int code) {
            super("provider error");
            this.code = code;
        }

        public int statusCode() {
            return code;
        }
    }

    @Test
    void aStatusIsFoundByTheUsualMethodNameAlsoUnderAWrapper() {
        assertThat(RetryingChat.statusOf(new ProviderError(429))).isEqualTo(429);
        assertThat(RetryingChat.statusOf(new RuntimeException("wrapped", new ProviderError(503)))).isEqualTo(503);
        assertThat(RetryingChat.statusOf(new RuntimeException("plain"))).isEqualTo(-1);
    }

    @Test
    void everyRetryIsACountedCallWhenTheBudgetIsInsideTheRetry() {
        Flaky flaky = new Flaky(status(503), status(503));
        RunBudget budget = RunBudget.of(10, 1000, 60_000);
        Chat chat = new RetryingChat(new BudgetedChat(flaky, budget), policy, waits::add);

        chat.complete(HI);

        assertThat(budget.calls()).isEqualTo(3);
    }
}
