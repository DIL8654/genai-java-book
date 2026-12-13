package dev.handsonai.agent;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

class GuardReportTest {

    static Trace trace(String id, String tenant, Span... guards) {
        return new Trace(id, tenant, "q", "kb", "DONE", 0, 10, List.of(guards));
    }

    static Span guard(int id, String rule, String status) {
        return new Span(id, -1, "guard", rule, 1, 2, status, Map.of("where", "x", "detail", "d"));
    }

    @Test
    void noEventsIsOneClearLine() {
        assertThat(GuardReport.render(List.of(trace("a", "acme")))).isEqualTo("No guard events in 1 run(s).\n");
        assertThat(GuardReport.render(List.of())).isEqualTo("No guard events in 0 run(s).\n");
    }

    @Test
    void eventsAreCountedPerRuleAndTenantInOrder() {
        String out = GuardReport.render(List.of(
                trace("a", "acme", guard(0, "url", "blocked"), guard(1, "url", "flagged")),
                trace("b", "globex", guard(0, "result-override", "blocked")),
                trace("c", "acme")));
        assertThat(out).contains("guard events in 3 run(s); 2 run(s) had at least one");
        String[] lines = out.split("\n");
        assertThat(lines[1]).startsWith("rule").contains("blocked").contains("flagged");
        assertThat(lines[2]).startsWith("result-override").contains("globex").endsWith("       1        0");
        assertThat(lines[3]).startsWith("url").contains("acme").endsWith("       1        1");
    }
}
