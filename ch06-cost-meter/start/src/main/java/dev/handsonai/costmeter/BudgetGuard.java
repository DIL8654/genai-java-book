package dev.handsonai.costmeter;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.LocalDate;

/**
 * Refuses a call BEFORE it is made if the tenant could go over its daily budget.
 * It uses the worst case, so the budget holds even when the answer is as long as allowed.
 */
public final class BudgetGuard {

    private final Ledger ledger;
    private final BigDecimal dailyBudget;
    private final Clock clock;

    public BudgetGuard(Ledger ledger, BigDecimal dailyBudget, Clock clock) {
        this.ledger = ledger;
        this.dailyBudget = dailyBudget;
        this.clock = clock;
    }

    public void check(String tenant, BigDecimal worstCase) {
        BigDecimal spent = ledger.spentOn(tenant, LocalDate.now(clock));
        if (spent.add(worstCase).compareTo(dailyBudget) > 0) {
            throw new BudgetExceededException(tenant, spent, worstCase, dailyBudget);
        }
    }
}
