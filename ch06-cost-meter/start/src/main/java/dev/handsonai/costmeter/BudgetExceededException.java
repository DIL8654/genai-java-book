package dev.handsonai.costmeter;

import java.math.BigDecimal;

/** The call was refused before it was made, because it could push the tenant over its daily budget. */
public final class BudgetExceededException extends RuntimeException {

    public BudgetExceededException(String tenant, BigDecimal spent, BigDecimal worstCase, BigDecimal budget) {
        super("Budget stop for " + tenant + ": spent " + spent.toPlainString() + " today, this call could cost up to "
                + worstCase.toPlainString() + ", daily budget is " + budget.toPlainString() + " USD.");
    }
}
