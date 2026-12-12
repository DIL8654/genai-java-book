package dev.handsonai.triage;

import java.util.List;

/** Either a valid Triage, or a list of problems in plain words. Never both. */
public record ParseResult(Triage triage, List<String> errors) {

    public boolean ok() {
        return errors.isEmpty();
    }

    static ParseResult failed(String error) {
        return new ParseResult(null, List.of(error));
    }
}
