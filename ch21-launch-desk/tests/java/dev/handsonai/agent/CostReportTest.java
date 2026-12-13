package dev.handsonai.agent;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

class CostReportTest {

    static Span span(int id, String kind, String name, long ms, Map<String, String> attrs) {
        return new Span(id, 0, kind, name, 0, ms, "ok", attrs);
    }

    static Trace trace(String id, String tenant, Span... spans) {
        List<Span> all = new ArrayList<>(List.of(spans));
        return new Trace(id, tenant, "q", "kb", "DONE", 0, 100, all);
    }

    static final Usage.Rates RATES = new Usage.Rates(1.0, 2.0);

    @Test
    void withoutCacheOrCascadeSpansItSaysSoAndStillShowsTheTime() {
        String out = CostReport.render(List.of(trace("a", "acme", span(1, "model", "chat", 100, Map.of()))), RATES);
        assertThat(out).contains("No cache or cascade spans in 1 run(s).");
        assertThat(out).contains("model chat");
    }

    @Test
    void hitsMissesRateAndSavedTokensAreCountedPerTenant() {
        Trace a = trace("a", "acme", span(1, "cache", "miss", 1, Map.of()), span(2, "model", "chat", 50, Map.of()),
                span(3, "cache", "hit", 1, Map.of("tokens_in_saved", "1000", "tokens_out_saved", "500")),
                span(4, "cache", "hit", 1, Map.of("tokens_in_saved", "1000", "tokens_out_saved", "500")));
        Trace g = trace("b", "globex", span(1, "cache", "miss", 1, Map.of()));

        String out = CostReport.render(List.of(a, g), RATES);

        String[] lines = out.split("\n");
        assertThat(lines[0]).contains("hit rate").contains("cost saved");
        assertThat(lines[1]).startsWith("acme").contains("67%").contains("3000");
        assertThat(lines[1]).endsWith("4.0000");
        assertThat(lines[2]).startsWith("globex").contains("0%");
        assertThat(lines[3]).startsWith("TOTAL").contains("50%");
    }

    @Test
    void aTenantWithNoLookupsHasADashForTheRate() {
        String out = CostReport.render(List.of(trace("a", "acme", span(1, "cascade", "kept", 1, Map.of()))), RATES);
        assertThat(out.split("\n")[1]).startsWith("acme").contains(" -");
    }

    @Test
    void keptAndEscalatedAreCounted() {
        String out = CostReport.render(List.of(trace("a", "acme", span(1, "cascade", "kept", 1, Map.of()), span(2, "cascade", "kept", 1, Map.of()),
                span(3, "cascade", "escalated", 1, Map.of("reason", "blank")))), RATES);
        String line = out.split("\n")[1];
        assertThat(line.replaceAll("\\s+", " ")).contains(" 2 1 ");
    }

    @Test
    void theTimeTableIsSortedByTotalTimeWithShareAndPercentiles() {
        Trace t = trace("a", "acme", span(1, "model", "chat", 100, Map.of()), span(2, "model", "chat", 300, Map.of()),
                span(3, "tool", "ask_kb", 100, Map.of()), span(4, "run", "acme", 500, Map.of()));

        String out = CostReport.render(List.of(t), RATES);

        String[] lines = out.split("\n");
        int head = 0;
        while (!lines[head].startsWith("where the time goes")) {
            head++;
        }
        assertThat(lines[head + 1]).startsWith("model chat").contains(" 2 ").contains("400").contains("80%").contains("100").contains("300");
        assertThat(lines[head + 2]).startsWith("tool ask_kb").contains("20%");
        assertThat(lines.length).isEqualTo(head + 3);
    }

    @Test
    void noTracesIsStillOneReadableReport() {
        String out = CostReport.render(List.of(), RATES);
        assertThat(out).contains("No cache or cascade spans in 0 run(s).").contains("(no model or tool spans)");
    }
}
