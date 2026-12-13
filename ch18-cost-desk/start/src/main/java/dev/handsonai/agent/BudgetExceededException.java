package dev.handsonai.agent;

/** A run used more than its budget. The message says which limit it hit, in words a customer-facing text can use. */
public final class BudgetExceededException extends RuntimeException {

    public BudgetExceededException(String reason) {
        super(reason);
    }
}
