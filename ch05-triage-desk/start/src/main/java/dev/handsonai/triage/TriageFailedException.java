package dev.handsonai.triage;

import java.util.List;

/** The model could not give a valid answer, even after one repair attempt. */
public final class TriageFailedException extends RuntimeException {

    private final List<String> errors;

    public TriageFailedException(List<String> errors) {
        super("The model's answer was still invalid after a repair attempt: " + String.join(" ", errors));
        this.errors = errors;
    }

    public List<String> errors() {
        return errors;
    }
}
