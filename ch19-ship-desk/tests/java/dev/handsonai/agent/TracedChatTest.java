package dev.handsonai.agent;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.List;
import java.util.concurrent.atomic.AtomicLong;
import org.junit.jupiter.api.Test;

class TracedChatTest {

    static Tracer tracer() {
        AtomicLong now = new AtomicLong(0);
        return new Tracer("r1", () -> now.getAndAdd(5));
    }

    static final List<Turn> MESSAGES = List.of(new Turn(Role.SYSTEM, "x".repeat(40)), new Turn(Role.USER, "Where is the secret plan?"));

    @Test
    void aCallBecomesOneModelSpanWithTheEstimatedTokens() {
        Tracer t = tracer();
        Chat chat = new TracedChat(messages -> "y".repeat(20), t);

        String reply = chat.complete(MESSAGES);

        Span s = t.finish("acme", "q", "kb", "DONE").spans().get(0);
        assertThat(reply).isEqualTo("y".repeat(20));
        assertThat(s.kind()).isEqualTo("model");
        assertThat(s.status()).isEqualTo("ok");
        assertThat(s.num("tokens_in")).isEqualTo((long) Tokens.of(MESSAGES));
        assertThat(s.num("tokens_out")).isEqualTo(5L);
    }

    @Test
    void aFailedCallIsAnErrorSpanAndTheFailureIsThrownAgain() {
        Tracer t = tracer();
        Chat chat = new TracedChat(messages -> {
            throw new ModelCallException(503, "busy", null);
        }, t);

        assertThatThrownBy(() -> chat.complete(MESSAGES)).isInstanceOf(ModelCallException.class);

        Span s = t.finish("acme", "q", "kb", "FAILED").spans().get(0);
        assertThat(s.status()).isEqualTo("error");
        assertThat(s.attrs().get("error")).startsWith("ModelCallException");
    }

    @Test
    void theTextOfTheCallIsNeverStored() {
        Tracer t = tracer();
        new TracedChat(messages -> "the answer is hunter2", t).complete(MESSAGES);

        String all = TraceStore.toJson(t.finish("acme", "q", "kb", "DONE"));

        assertThat(all).doesNotContain("secret plan");
        assertThat(all).doesNotContain("hunter2");
    }

    @Test
    void everyRetryIsItsOwnSpan() {
        Tracer t = tracer();
        int[] calls = {0};
        Chat flaky = messages -> {
            if (++calls[0] < 3) {
                throw new ModelCallException(503, "busy", null);
            }
            return "ok";
        };
        Chat chat = new RetryingChat(new TracedChat(flaky, t), new RetryPolicy(3, 1, 1), ms -> {});

        chat.complete(MESSAGES);

        Trace trace = t.finish("acme", "q", "kb", "DONE");
        assertThat(trace.modelCalls()).isEqualTo(3);
        assertThat(trace.failedModelCalls()).isEqualTo(2);
    }

    @Test
    void aBudgetStopInsideTheTraceIsSeenAsAnErrorSpan() {
        Tracer t = tracer();
        Chat chat = new TracedChat(new BudgetedChat(messages -> "ok", RunBudget.of(0, 1000, 1000)), t);

        assertThatThrownBy(() -> chat.complete(MESSAGES)).isInstanceOf(BudgetExceededException.class);

        assertThat(t.finish("acme", "q", "kb", "OVER_BUDGET").spans().get(0).attrs().get("error")).startsWith("BudgetExceededException");
    }
}
