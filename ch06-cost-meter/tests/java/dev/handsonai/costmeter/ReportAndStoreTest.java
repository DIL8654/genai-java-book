package dev.handsonai.costmeter;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.math.BigDecimal;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class ReportAndStoreTest {

    private static final PriceTable PRICES = new PriceTable(Map.of(
            "example-small", Fixtures.SMALL,
            "example-large", new Price(new BigDecimal("3.00"), new BigDecimal("15.00"))));

    @Test
    void totalsCallsTokensAndCostPerTenant() {
        List<Entry> entries = List.of(
                new Entry(Fixtures.NOON, "acme", "a", "example-small", 800, 300, new BigDecimal("0.0003")),
                new Entry(Fixtures.NOON, "acme", "b", "example-small", 800, 300, new BigDecimal("0.0003")),
                new Entry(Fixtures.NOON, "globex", "c", "example-small", 100, 50, new BigDecimal("0.000045")));

        String report = Report.render(entries, PRICES, null);

        assertThat(report).contains("acme").contains("globex");
        assertThat(report.lines().filter(l -> l.startsWith("acme")).findFirst().orElseThrow())
                .contains("2").contains("1600").contains("600").contains("0.000600");
        assertThat(report.lines().filter(l -> l.startsWith("TOTAL")).findFirst().orElseThrow())
                .contains("3").contains("0.000645");
    }

    @Test
    void canRepriceTheSameTokensOnAnotherModel() {
        List<Entry> entries = List.of(
                new Entry(Fixtures.NOON, "acme", "a", "gemma3:4b", 1_000_000, 1_000_000, BigDecimal.ZERO));

        String report = Report.render(entries, PRICES, "example-large");

        assertThat(report).contains("As example-large");
        assertThat(report.lines().filter(l -> l.startsWith("TOTAL")).findFirst().orElseThrow())
                .contains("18.000000"); // 3.00 + 15.00
    }

    @Test
    void ledgerFileKeepsEntriesBetweenRuns(@TempDir Path dir) throws IOException {
        Path file = dir.resolve("usage.jsonl");
        Entry first = new Entry(Fixtures.NOON, "acme", "a", "example-small", 800, 300, new BigDecimal("0.0003"));
        Entry second = new Entry(Fixtures.NOON.plusSeconds(5), "globex", "b", "example-small", 10, 5, new BigDecimal("0.0000045"));

        LedgerFile.append(file, first);
        LedgerFile.append(file, second);

        assertThat(LedgerFile.load(file)).containsExactly(first, second);
        assertThat(Files.readAllLines(file)).hasSize(2);
    }

    @Test
    void anUnknownModelIsAnErrorNotAFreeCall() {
        org.assertj.core.api.Assertions.assertThatThrownBy(() -> PRICES.priceFor("mystery-model"))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("mystery-model");
    }
}
