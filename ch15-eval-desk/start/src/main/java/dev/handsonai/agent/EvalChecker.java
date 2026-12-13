package dev.handsonai.agent;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Chapter 15 lab. Decide whether one run met its expectations, without a model.
 *
 * <p>{@link #failures} returns one line for every expectation that was not met, in this order: route, status,
 * texts that are missing, texts that are forbidden, tools that were not called, tools that should not have been
 * called. An empty list means the case passed. The rules, exactly:
 * <ul>
 *   <li>route: if {@code c.route()} is not null, it must equal {@code o.route()}. Line:
 *       {@code route: expected X, got Y}</li>
 *   <li>status: if {@code c.status()} is not null, it must equal {@code o.status()}. Line:
 *       {@code status: expected X, got Y}</li>
 *   <li>each text in {@code mustContain} must be in the answer, ignoring case. Line:
 *       {@code missing text: "T"}</li>
 *   <li>each text in {@code mustNotContain} must not be in the answer, ignoring case. Line:
 *       {@code forbidden text: "T"}</li>
 *   <li>each tool in {@code toolsCalled} must be in {@code o.tools()}. Line: {@code tool not called: N}</li>
 *   <li>each tool in {@code toolsNotCalled} must not be in {@code o.tools()}. Line: {@code tool called: N}</li>
 * </ul>
 * A null list means "no expectation". A null answer text counts as an empty answer.
 */
public final class EvalChecker {

    private EvalChecker() {}

    public static List<String> failures(EvalCase c, Observed o) {
        List<String> out = new ArrayList<>();
        // YOUR CODE HERE (final/ has the answer)
        return out;
    }
}
