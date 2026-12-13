package dev.handsonai.agent;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicLong;
import org.junit.jupiter.api.Test;

class CachedChatTest {

    static final List<Turn> Q = List.of(new Turn(Role.SYSTEM, "x".repeat(40)), new Turn(Role.USER, "How long do you keep tickets?"));

    static Tracer tracer() {
        AtomicLong now = new AtomicLong(0);
        return new Tracer("r1", () -> now.getAndAdd(2));
    }

    static ChatCache cache() {
        return new ChatCache(10, 100_000, () -> 0, null);
    }

    @Test
    void theSecondSameQuestionIsAnsweredFromTheCacheWithoutTheModel() {
        AtomicInteger calls = new AtomicInteger();
        Tracer t = tracer();
        Chat chat = new CachedChat(m -> "reply " + calls.incrementAndGet(), cache(), "acme", t);

        assertThat(chat.complete(Q)).isEqualTo("reply 1");
        assertThat(chat.complete(Q)).isEqualTo("reply 1");
        assertThat(calls.get()).isEqualTo(1);

        List<Span> spans = t.finish("acme", "q", "kb", "DONE").ofKind("cache");
        assertThat(spans.stream().map(Span::name).toList()).isEqualTo(List.of("miss", "hit"));
    }

    @Test
    void aHitRecordsTheTokensItSaved() {
        Tracer t = tracer();
        Chat chat = new CachedChat(m -> "twelve chars", cache(), "acme", t);
        chat.complete(Q);
        chat.complete(Q);

        Span hit = t.finish("acme", "q", "kb", "DONE").ofKind("cache").get(1);

        assertThat(hit.num("tokens_in_saved")).isEqualTo((long) Tokens.of(Q));
        assertThat(hit.num("tokens_out_saved")).isEqualTo((long) Tokens.estimate("twelve chars"));
    }

    @Test
    void anotherTenantNeverGetsTheAnswerOfThisOne() {
        AtomicInteger calls = new AtomicInteger();
        ChatCache shared = cache();
        new CachedChat(m -> "for acme " + calls.incrementAndGet(), shared, "acme", tracer()).complete(Q);

        String other = new CachedChat(m -> "for globex " + calls.incrementAndGet(), shared, "globex", tracer()).complete(Q);

        assertThat(other).isEqualTo("for globex 2");
    }

    @Test
    void aDifferentQuestionIsAMiss() {
        AtomicInteger calls = new AtomicInteger();
        Chat chat = new CachedChat(m -> "r" + calls.incrementAndGet(), cache(), "acme", tracer());
        chat.complete(Q);
        chat.complete(List.of(new Turn(Role.USER, "something else")));
        assertThat(calls.get()).isEqualTo(2);
    }

    @Test
    void aBlankReplyIsNotKept() {
        AtomicInteger calls = new AtomicInteger();
        Chat chat = new CachedChat(m -> {
            calls.incrementAndGet();
            return "  ";
        }, cache(), "acme", tracer());
        chat.complete(Q);
        chat.complete(Q);
        assertThat(calls.get()).isEqualTo(2);
    }

    @Test
    void aFailureIsNotKeptAndIsThrownAgain() {
        AtomicInteger calls = new AtomicInteger();
        Chat chat = new CachedChat(m -> {
            if (calls.incrementAndGet() == 1) {
                throw new ModelCallException(503, "busy", null);
            }
            return "ok";
        }, cache(), "acme", tracer());
        try {
            chat.complete(Q);
        } catch (ModelCallException expected) {
            assertThat(chat.complete(Q)).isEqualTo("ok");
        }
    }

    @Test
    void theTextOfTheAnswerIsNeverInTheTrace() {
        Tracer t = tracer();
        Chat chat = new CachedChat(m -> "the secret answer", cache(), "acme", t);
        chat.complete(Q);
        chat.complete(Q);
        assertThat(TraceStore.toJson(t.finish("acme", "q", "kb", "DONE"))).doesNotContain("secret answer");
    }
}
