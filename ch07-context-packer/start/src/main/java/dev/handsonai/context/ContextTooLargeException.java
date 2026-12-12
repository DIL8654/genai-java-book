package dev.handsonai.context;

/** The parts that cannot be dropped (instructions and question) do not fit in the budget. */
public class ContextTooLargeException extends RuntimeException {
    public ContextTooLargeException(int needed, int budget) {
        super("The instructions and the question alone need " + needed + " tokens, but the budget is " + budget + ".");
    }
}
