package dev.handsonai.costmeter;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import org.junit.jupiter.api.Test;

class LedgerAndBudgetTest {

    @Test
    void sumsOneTenantsSpendForOneDayOnly() {
        Ledger ledger = new Ledger(List.of(
                Fixtures.entry("acme", Fixtures.NOON, "0.004"),
                Fixtures.entry("acme", Fixtures.NOON.plusSeconds(60), "0.001"),
                Fixtures.entry("acme", Instant.parse("2026-12-11T23:59:59Z"), "0.500"), // yesterday
                Fixtures.entry("globex", Fixtures.NOON, "0.200")));                       // someone else

        assertThat(ledger.spentOn("acme", LocalDate.parse("2026-12-12"))).isEqualByComparingTo("0.005");
    }

    @Test
    void allowsACallThatFitsTheBudget() {
        Ledger ledger = new Ledger(List.of(Fixtures.entry("acme", Fixtures.NOON, "0.004")));
        BudgetGuard guard = new BudgetGuard(ledger, new BigDecimal("0.010"), Fixtures.clockAt(Fixtures.NOON));

        guard.check("acme", new BigDecimal("0.006")); // exactly the budget: allowed
    }

    @Test
    void refusesACallThatCouldGoOverTheBudget() {
        Ledger ledger = new Ledger(List.of(Fixtures.entry("acme", Fixtures.NOON, "0.004")));
        BudgetGuard guard = new BudgetGuard(ledger, new BigDecimal("0.010"), Fixtures.clockAt(Fixtures.NOON));

        assertThatThrownBy(() -> guard.check("acme", new BigDecimal("0.007")))
                .isInstanceOf(BudgetExceededException.class)
                .hasMessageContaining("acme");
    }

    @Test
    void oneTenantsSpendDoesNotBlockAnother() {
        Ledger ledger = new Ledger(List.of(Fixtures.entry("acme", Fixtures.NOON, "0.009")));
        BudgetGuard guard = new BudgetGuard(ledger, new BigDecimal("0.010"), Fixtures.clockAt(Fixtures.NOON));

        guard.check("globex", new BigDecimal("0.005"));
    }

    @Test
    void theBudgetStartsAgainTheNextDay() {
        Ledger ledger = new Ledger(List.of(Fixtures.entry("acme", Fixtures.NOON, "0.009")));
        BudgetGuard guard = new BudgetGuard(ledger, new BigDecimal("0.010"),
                Fixtures.clockAt(Fixtures.NOON.plusSeconds(24 * 3600)));

        guard.check("acme", new BigDecimal("0.005"));
    }
}
