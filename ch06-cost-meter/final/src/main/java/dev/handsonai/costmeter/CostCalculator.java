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
        BigDecimal input = price.inputPerMillion().multiply(BigDecimal.valueOf(usage.inputTokens()));
        BigDecimal output = price.outputPerMillion().multiply(BigDecimal.valueOf(usage.outputTokens()));
        // Dividing by one million always ends, so this is exact. No rounding until we print.
        return input.add(output).divide(MILLION);
    }

    /** The most a call could cost: the estimated prompt, plus the model using its whole output allowance. */
    public static BigDecimal worstCase(String promptText, int maxOutputTokens, Price price) {
        return cost(new Usage(estimateTokens(promptText), maxOutputTokens), price);
    }
}
