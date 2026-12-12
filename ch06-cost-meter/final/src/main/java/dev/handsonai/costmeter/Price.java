package dev.handsonai.costmeter;

import java.math.BigDecimal;

/** What a model charges, in USD per million tokens. */
public record Price(BigDecimal inputPerMillion, BigDecimal outputPerMillion) {}
