package dev.handsonai.agent;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicLong;
import org.junit.jupiter.api.Test;

class CascadeChatTest {

    static final List<Turn> Q = List.of(new Turn(Role.USER, "q"));

    static Tracer tracer() {
        AtomicLong now = new AtomicLong(0);
        return new Tracer("r1", () -> now.getAndAdd(2));
    }

    static Span only(Tracer t) {
        return t.finish("acme", "q", "kb", "DONE").ofKind("cascade").get(0);
    }

    @Test
    void aGoodReplyFromTheSmallModelIsKeptAndTheLargeIsNotCalled() {
        AtomicInteger large = new AtomicInteger();
        Tracer t = tracer();
        Chat chat = new CascadeChat(m -> "small", m -> {
            large.incrementAndGet();
            return "large";
        }, t);

        assertThat(chat.complete(Q)).isEqualTo("small");
        assertThat(large.get()).isEqualTo(0);
        assertThat(only(t).name()).isEqualTo("kept");
    }

    @Test
    void aBlankReplyGoesToTheLargeModel() {
        Tracer t = tracer();
        Chat chat = new CascadeChat(m -> " ", m -> "large", t);

        assertThat(chat.complete(Q)).isEqualTo("large");
        Span s = only(t);
        assertThat(s.name()).isEqualTo("escalated");
        assertThat(s.attrs().get("reason")).isEqualTo("blank");
    }

    @Test
    void aCutOffReplyGoesToTheLargeModel() {
        Tracer t = tracer();
        Chat chat = new CascadeChat(m -> "{\"tool\": \"x\"", m -> "{\"final\": \"done\"}", t);

        assertThat(chat.complete(Q)).isEqualTo("{\"final\": \"done\"}");
        assertThat(only(t).attrs().get("reason")).isEqualTo("cut-off");
    }

    @Test
    void aFailedSmallModelGoesToTheLargeModel() {
        Tracer t = tracer();
        Chat chat = new CascadeChat(m -> {
            throw new ModelCallException(503, "busy", null);
        }, m -> "large", t);

        assertThat(chat.complete(Q)).isEqualTo("large");
        assertThat(only(t).attrs().get("reason")).isEqualTo("error");
    }

    @Test
    void aBudgetStopIsNotHiddenByTheCascade() {
        AtomicInteger large = new AtomicInteger();
        Chat chat = new CascadeChat(m -> {
            throw new BudgetExceededException("too many calls");
        }, m -> {
            large.incrementAndGet();
            return "large";
        }, tracer());

        assertThatThrownBy(() -> chat.complete(Q)).isInstanceOf(BudgetExceededException.class);
        assertThat(large.get()).isEqualTo(0);
    }

    @Test
    void aFailureOfTheLargeModelIsNotHidden() {
        Chat chat = new CascadeChat(m -> "", m -> {
            throw new ModelCallException(500, "down", null);
        }, tracer());
        assertThatThrownBy(() -> chat.complete(Q)).isInstanceOf(ModelCallException.class);
    }
}
