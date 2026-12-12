package dev.handsonai.costmeter;

import static org.assertj.core.api.Assertions.assertThat;

import java.math.BigDecimal;
import org.junit.jupiter.api.Test;

class CostCalculatorTest {

    @Test
    void pricesInputAndOutputSeparately() {
        // 1,000,000 input at 0.15 plus 1,000,000 output at 0.60
        BigDecimal cost = CostCalculator.cost(new Usage(1_000_000, 1_000_000), Fixtures.SMALL);

        assertThat(cost).isEqualByComparingTo("0.75");
    }

    @Test
    void handlesSmallCallsWithoutLosingPrecision() {
        // 800 in and 300 out: 0.00012 + 0.00018
        assertThat(CostCalculator.cost(new Usage(800, 300), Fixtures.SMALL)).isEqualByComparingTo("0.0003");
    }

    @Test
    void aFreeModelCostsNothing() {
        Price free = new Price(BigDecimal.ZERO, BigDecimal.ZERO);

        assertThat(CostCalculator.cost(new Usage(5_000, 5_000), free)).isEqualByComparingTo("0");
    }

    @Test
    void estimatesAboutOneTokenPerFourCharactersRoundingUp() {
        assertThat(CostCalculator.estimateTokens("")).isEqualTo(0);
        assertThat(CostCalculator.estimateTokens("abcd")).isEqualTo(1);
        assertThat(CostCalculator.estimateTokens("abcde")).isEqualTo(2);
    }

    @Test
    void worstCaseAssumesTheWholeOutputAllowanceIsUsed() {
        // prompt of 4,000 characters is about 1,000 tokens, plus 300 output tokens
        BigDecimal worst = CostCalculator.worstCase("x".repeat(4_000), 300, Fixtures.SMALL);

        assertThat(worst).isEqualByComparingTo(CostCalculator.cost(new Usage(1_000, 300), Fixtures.SMALL));
        assertThat(worst).isGreaterThan(CostCalculator.cost(new Usage(1_000, 10), Fixtures.SMALL));
    }
}
