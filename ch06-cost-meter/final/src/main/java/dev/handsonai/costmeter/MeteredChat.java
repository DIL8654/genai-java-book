package dev.handsonai.costmeter;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.util.UUID;

/**
 * Every model call goes through here. Before the call: estimate the worst case and check the budget.
 * After the call: take the provider's token counts, work out the cost and write it to the ledger.
 */
public final class MeteredChat {

    /** The answer, and what it cost. `source` says whether the token counts were reported or estimated. */
    public record Answer(String text, Usage usage, BigDecimal cost, String source) {}

    private final Completion model;
    private final String modelName;
    private final Price price;
    private final int maxOutputTokens;
    private final Ledger ledger;
    private final BudgetGuard guard;
    private final Clock clock;

    public MeteredChat(Completion model, String modelName, Price price, int maxOutputTokens,
                       Ledger ledger, BudgetGuard guard, Clock clock) {
        this.model = model;
        this.modelName = modelName;
        this.price = price;
        this.maxOutputTokens = maxOutputTokens;
        this.ledger = ledger;
        this.guard = guard;
        this.clock = clock;
    }

    public Answer ask(String tenant, String system, String user) {
        BigDecimal worst = CostCalculator.worstCase(system + user, maxOutputTokens, price);
        guard.check(tenant, worst); // throws BudgetExceededException, and no model call is made

        Completion.Result result = model.complete(system, user);

        boolean reported = result.inputTokens() != null && result.outputTokens() != null;
        Usage usage = reported
                ? new Usage(result.inputTokens(), result.outputTokens())
                : new Usage(CostCalculator.estimateTokens(system + user), CostCalculator.estimateTokens(result.text()));
        BigDecimal cost = CostCalculator.cost(usage, price);

        ledger.add(new Entry(Instant.now(clock), tenant, UUID.randomUUID().toString().substring(0, 8),
                modelName, usage.inputTokens(), usage.outputTokens(), cost));
        return new Answer(result.text(), usage, cost, reported ? "reported" : "estimated");
    }
}
