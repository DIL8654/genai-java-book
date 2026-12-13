package dev.handsonai.agent;

import java.util.List;

/** A chat model that checks the run's budget before every call. Wrap the real model once per run. */
public final class BudgetedChat implements Chat {

    private final Chat inner;
    private final RunBudget budget;

    public BudgetedChat(Chat inner, RunBudget budget) {
        this.inner = inner;
        this.budget = budget;
    }

    @Override
    public String complete(List<Turn> messages) {
        budget.charge(messages);
        return inner.complete(messages);
    }
}
