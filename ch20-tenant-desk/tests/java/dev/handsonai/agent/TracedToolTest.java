package dev.handsonai.agent;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicLong;
import org.junit.jupiter.api.Test;

class TracedToolTest {

    record Fake(String name, boolean approval, java.util.function.Function<Map<String, String>, String> body) implements Tool {
        public String description() {
            return "a fake tool";
        }

        public List<String> params() {
            return List.of("id");
        }

        public boolean needsApproval() {
            return approval;
        }

        public String run(Map<String, String> args, ToolContext context) {
            return body.apply(args);
        }
    }

    static Tracer tracer() {
        AtomicLong now = new AtomicLong(0);
        return new Tracer("r1", () -> now.getAndAdd(3));
    }

    static final ToolContext CONTEXT = new ToolContext("acme", "r1");

    @Test
    void aToolThatRanIsOneSpanWithItsCleanedArgumentsAndTheSizeOfTheResult() {
        Tracer t = tracer();
        Tool tool = new TracedTool(new Fake("lookup_ticket", false, a -> "Ticket T-1001: open"), t);

        String result = tool.run(Map.of("id", "T-1001", "note", "mail anna@acme.example"), CONTEXT);

        Span s = t.finish("acme", "q", "kb", "DONE").spans().get(0);
        assertThat(result).isEqualTo("Ticket T-1001: open");
        assertThat(s.kind()).isEqualTo("tool");
        assertThat(s.name()).isEqualTo("lookup_ticket");
        assertThat(s.attrs().get("args")).isEqualTo("id=T-1001, note=mail [email]");
        assertThat(s.num("result_chars")).isEqualTo(19L);
    }

    @Test
    void theResultItselfIsNotStored() {
        Tracer t = tracer();
        new TracedTool(new Fake("lookup_ticket", false, a -> "Ticket T-1001: customer phone 004791234567"), t).run(Map.of("id", "T-1001"), CONTEXT);

        assertThat(TraceStore.toJson(t.finish("acme", "q", "kb", "DONE"))).doesNotContain("91234567");
    }

    @Test
    void aToolThatFailsIsAnErrorSpanAndTheFailureIsThrownAgain() {
        Tracer t = tracer();
        Tool tool = new TracedTool(new Fake("create_ticket", true, a -> {
            throw new IllegalArgumentException("missing title");
        }), t);

        assertThatThrownBy(() -> tool.run(Map.of(), CONTEXT)).isInstanceOf(IllegalArgumentException.class);

        Span s = t.finish("acme", "q", "kb", "DONE").spans().get(0);
        assertThat(s.status()).isEqualTo("error");
        assertThat(s.attrs().get("error")).isEqualTo("IllegalArgumentException: missing title");
    }

    @Test
    void theWrapperLooksExactlyLikeTheToolInsideIt() {
        Tool tool = new TracedTool(new Fake("create_ticket", true, a -> ""), tracer());

        assertThat(tool.name()).isEqualTo("create_ticket");
        assertThat(tool.description()).isEqualTo("a fake tool");
        assertThat(tool.params()).containsExactly("id");
        assertThat(tool.needsApproval()).isTrue();
    }

    @Test
    void wrapAllWrapsEveryToolAndKeepsTheirOrder() {
        List<Tool> wrapped = TracedTool.wrapAll(List.of(new Fake("a", false, x -> ""), new Fake("b", false, x -> "")), tracer());

        assertThat(wrapped.stream().map(Tool::name).toList()).containsExactly("a", "b");
        assertThat(wrapped.get(0)).isInstanceOf(TracedTool.class);
    }
}
