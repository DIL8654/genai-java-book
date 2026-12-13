package dev.handsonai.agent;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicLong;
import org.junit.jupiter.api.Test;

class TracerTest {

    /** A clock that moves 10 ms every time it is read. */
    static Tracer tracer(String id) {
        AtomicLong now = new AtomicLong(1000);
        return new Tracer(id, () -> now.getAndAdd(10));
    }

    @Test
    void aSpanThatStartsInsideAnotherIsItsChild() {
        Tracer t = tracer("r1");
        t.begin("run", "acme");
        t.begin("model", "chat");
        t.end("ok", Map.of());
        t.begin("tool", "lookup_ticket");
        t.end("ok", Map.of());
        t.end("ok", Map.of());

        Trace trace = t.finish("acme", "q", "kb", "DONE");

        assertThat(trace.spans()).hasSize(3);
        assertThat(trace.spans().get(0).parent()).isEqualTo(-1);
        assertThat(trace.spans().get(1).parent()).isEqualTo(0);
        assertThat(trace.spans().get(2).parent()).isEqualTo(0);
        assertThat(trace.spans().get(1).kind()).isEqualTo("model");
    }

    @Test
    void theSpansAreInTheOrderTheyStartedEvenThoughTheEndInTheOtherOrder() {
        Tracer t = tracer("r1");
        t.begin("run", "acme");
        t.begin("model", "chat");
        t.end("ok", Map.of());
        t.end("ok", Map.of());

        List<Span> spans = t.finish("acme", "q", "kb", "DONE").spans();

        assertThat(spans.get(0).kind()).isEqualTo("run");
        assertThat(spans.get(1).kind()).isEqualTo("model");
        assertThat(spans.get(0).millis()).isGreaterThan(spans.get(1).millis());
    }

    @Test
    void aSpanThatWasNeverEndedIsClosedAsAnError() {
        Tracer t = tracer("r1");
        t.begin("run", "acme");
        t.begin("model", "chat");

        Trace trace = t.finish("acme", "q", "kb", "ERROR");

        assertThat(trace.spans()).hasSize(2);
        assertThat(trace.spans().get(0).status()).isEqualTo("error");
        assertThat(trace.spans().get(1).attrs().get("error")).isEqualTo("the span was never ended");
    }

    @Test
    void runEndsTheSpanOkAndReturnsTheResult() {
        Tracer t = tracer("r1");

        String result = t.run("tool", "x", () -> "value");

        assertThat(result).isEqualTo("value");
        assertThat(t.finish("acme", "q", "kb", "DONE").spans().get(0).status()).isEqualTo("ok");
    }

    @Test
    void runRecordsAFailureAndThrowsItAgain() {
        Tracer t = tracer("r1");

        assertThatThrownBy(() -> t.run("tool", "x", () -> {
            throw new IllegalStateException("boom");
        })).isInstanceOf(IllegalStateException.class);

        Span s = t.finish("acme", "q", "", "ERROR").spans().get(0);
        assertThat(s.status()).isEqualTo("error");
        assertThat(s.attrs().get("error")).isEqualTo("IllegalStateException: boom");
    }

    @Test
    void aTraceHasTheTimesOfItsFirstSpanAndOfTheFinish() {
        Tracer t = tracer("r1");
        t.begin("run", "acme");
        t.end("ok", Map.of());

        Trace trace = t.finish("acme", "q", "kb", "DONE");

        assertThat(trace.startMs()).isEqualTo(1000L);
        assertThat(trace.endMs()).isGreaterThan(trace.startMs());
        assertThat(trace.id()).isEqualTo("r1");
    }

    @Test
    void theQuestionIsCleanedAndOnOneLine() {
        Trace trace = tracer("r1").finish("acme", "Mail anna@acme.example\nabout   it", "kb", "DONE");

        assertThat(trace.question()).isEqualTo("Mail [email] about it");
    }

    @Test
    void aLongQuestionIsCutAtTwoHundredCharacters() {
        Trace trace = tracer("r1").finish("acme", "word ".repeat(100), "kb", "DONE");

        assertThat(trace.question().length()).isEqualTo(Tracer.MAX_TEXT);
        assertThat(trace.question()).endsWith("…");
    }

    @Test
    void aMissingRouteBecomesAnEmptyText() {
        assertThat(tracer("r1").finish("acme", "q", null, "ERROR").route()).isEqualTo("");
    }

    @Test
    void toolArgumentsAreShownInAlphabeticalOrderAndCleaned() {
        String text = Tracer.argsText(Map.of("note", "mail anna@acme.example", "id", "T-1001"));

        assertThat(text).isEqualTo("id=T-1001, note=mail [email]");
    }

    @Test
    void anExceptionIsDescribedByItsNameAndACleanedMessage() {
        assertThat(Tracer.describe(new RuntimeException("bad key sk-abc123def456ghi789"))).isEqualTo("RuntimeException: bad key [secret]");
        assertThat(Tracer.describe(new RuntimeException())).isEqualTo("RuntimeException");
    }
}
