package dev.handsonai.agent;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicLong;
import org.junit.jupiter.api.Test;

class TracedTest {

    static Tracer tracer() {
        AtomicLong now = new AtomicLong(0);
        return new Tracer("r1", () -> now.getAndAdd(7));
    }

    @Test
    void aFinishedRunIsHandedToTheSinkWithItsRouteAndStatus() {
        List<Trace> sink = new ArrayList<>();
        Tracer t = tracer();

        TeamResult r = Traced.run(t, "acme", "What is T-1001?", () -> {
            t.begin("model", "chat");
            t.end("ok", Map.of("tokens_in", "10", "tokens_out", "5"));
            return new TeamResult(TeamResult.Status.DONE, "It is open.", "tickets", null, List.of());
        }, sink::add);

        assertThat(r.text()).isEqualTo("It is open.");
        assertThat(sink).hasSize(1);
        Trace trace = sink.get(0);
        assertThat(trace.route()).isEqualTo("tickets");
        assertThat(trace.status()).isEqualTo("DONE");
        assertThat(trace.spans().get(0).kind()).isEqualTo("run");
        assertThat(trace.spans().get(1).parent()).isEqualTo(0);
        assertThat(trace.modelCalls()).isEqualTo(1);
    }

    @Test
    void aRunThatThrowsStillLeavesATraceWithTheStatusError() {
        List<Trace> sink = new ArrayList<>();

        assertThatThrownBy(() -> Traced.run(tracer(), "acme", "q", () -> {
            throw new IllegalStateException("the tool server died");
        }, sink::add)).isInstanceOf(IllegalStateException.class);

        assertThat(sink).hasSize(1);
        assertThat(sink.get(0).status()).isEqualTo("ERROR");
        assertThat(sink.get(0).spans().get(0).attrs().get("error")).isEqualTo("IllegalStateException: the tool server died");
        assertThat(sink.get(0).bad()).isTrue();
    }
}
