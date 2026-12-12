package dev.handsonai.costmeter;

import java.math.BigDecimal;

/** The money arithmetic. Plain code, no model, no network. */
public final class CostCalculator {

    private static final BigDecimal MILLION = BigDecimal.valueOf(1_000_000);

    private CostCalculator() {}

    /** A rough token count: about one token per four characters. Rounds up. The model's own count wins after the call. */
    public static long estimateTokens(String text) {
        return (text.length() + 3) / 4;
    }

    /** What a call really cost, from the token counts. Price is per million tokens. */
    public static BigDecimal cost(Usage usage, Price price) {
        // LAB: write this (book section 6.9).
        //   cost = (inputTokens * inputPerMillion + outputTokens * outputPerMillion) / 1,000,000
        // Use BigDecimal, never double, for money. MILLION is defined above.
        return BigDecimal.ZERO;
    }

    /** The most a call could cost: the estimated prompt, plus the model using its whole output allowance. */
    public static BigDecimal worstCase(String promptText, int maxOutputTokens, Price price) {
        // LAB: write this (book section 6.9).
        //   input tokens = estimateTokens(promptText), output tokens = maxOutputTokens
        //   then reuse cost(...)
        return BigDecimal.ZERO;
    }
}
