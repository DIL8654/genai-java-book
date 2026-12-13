package dev.handsonai.agent;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

class UsageTest {

    /** A trace with this tenant, status and time, one model call and one tool call. */
    static Trace t(String id, String tenant, String status, long millis, long in, long out) {
        return new Trace(id, tenant, "q", "kb", status, 0, millis, List.of(
                new Span(0, -1, "run", tenant, 0, millis, "ok", Map.of()),
                new Span(1, 0, "model", "chat", 0, 10, "ok", Map.of("tokens_in", String.valueOf(in), "tokens_out", String.valueOf(out))),
                new Span(2, 0, "tool", "ask_kb", 10, 20, "ok", Map.of())));
    }

    static final Usage.Rates FREE = new Usage.Rates(0, 0);

    @Test
    void theCostIsTokensInThousandsTimesThePrice() {
        Usage.Rates rates = new Usage.Rates(0.5, 1.5);

        assertThat(rates.cost(2000, 1000)).isEqualTo(2.5);
        assertThat(rates.cost(0, 0)).isEqualTo(0.0);
    }

    @Test
    void theRowsAreOnePerTenantInAlphabeticalOrder() {
        Map<String, Usage.Row> rows = Usage.byTenant(List.of(t("1", "globex", "DONE", 100, 10, 5), t("2", "acme", "DONE", 200, 20, 5)), FREE);

        assertThat(List.copyOf(rows.keySet())).containsExactly("acme", "globex");
    }

    @Test
    void aRowAddsUpRunsCallsTokensAndTime() {
        Map<String, Usage.Row> rows = Usage.byTenant(List.of(t("1", "acme", "DONE", 100, 10, 5), t("2", "acme", "FAILED", 300, 20, 7)), FREE);

        Usage.Row r = rows.get("acme");
        assertThat(r.runs()).isEqualTo(2);
        assertThat(r.badRuns()).isEqualTo(1);
        assertThat(r.modelCalls()).isEqualTo(2);
        assertThat(r.toolCalls()).isEqualTo(2);
        assertThat(r.tokensIn()).isEqualTo(30L);
        assertThat(r.tokensOut()).isEqualTo(12L);
        assertThat(r.averageMillis()).isEqualTo(200L);
    }

    @Test
    void theCostOfARowIsTheCostOfItsTokens() {
        Map<String, Usage.Row> rows = Usage.byTenant(List.of(t("1", "acme", "DONE", 100, 1000, 1000)), new Usage.Rates(1.0, 2.0));

        assertThat(rows.get("acme").cost()).isEqualTo(3.0);
    }

    @Test
    void theTotalIsTheSumOfAllRows() {
        Map<String, Usage.Row> rows = Usage.byTenant(List.of(t("1", "acme", "DONE", 100, 10, 5), t("2", "globex", "DONE", 100, 20, 5)), FREE);

        assertThat(Usage.total(rows).runs()).isEqualTo(2);
        assertThat(Usage.total(rows).tokensIn()).isEqualTo(30L);
    }

    @Test
    void noTracesGiveNoRowsAndATotalOfZero() {
        Map<String, Usage.Row> rows = Usage.byTenant(List.of(), FREE);

        assertThat(rows.size()).isEqualTo(0);
        assertThat(Usage.total(rows).runs()).isEqualTo(0);
        assertThat(Usage.total(rows).averageMillis()).isEqualTo(0L);
    }

    @Test
    void theTableHasAHeaderOneLinePerTenantAndATotal() {
        String text = Usage.render(Usage.byTenant(List.of(t("1", "acme", "DONE", 100, 10, 5)), new Usage.Rates(1, 1)));
        List<String> lines = List.of(text.split("\n"));

        assertThat(lines).hasSize(3);
        assertThat(lines.get(0)).contains("tenant");
        assertThat(lines.get(1)).startsWith("acme");
        assertThat(lines.get(2)).startsWith("TOTAL");
        assertThat(lines.get(1)).contains("0.0150");
    }
}
