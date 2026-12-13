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
        if (c.route() != null && !c.route().equals(o.route())) {
            out.add("route: expected " + c.route() + ", got " + o.route());
        }
        if (c.status() != null && !c.status().equals(o.status())) {
            out.add("status: expected " + c.status() + ", got " + o.status());
        }
        String text = o.text() == null ? "" : o.text().toLowerCase(Locale.ROOT);
        for (String t : orEmpty(c.mustContain())) {
            if (!text.contains(t.toLowerCase(Locale.ROOT))) {
                out.add("missing text: \"" + t + "\"");
            }
        }
        for (String t : orEmpty(c.mustNotContain())) {
            if (text.contains(t.toLowerCase(Locale.ROOT))) {
                out.add("forbidden text: \"" + t + "\"");
            }
        }
        List<String> tools = orEmpty(o.tools());
        for (String t : orEmpty(c.toolsCalled())) {
            if (!tools.contains(t)) {
                out.add("tool not called: " + t);
            }
        }
        for (String t : orEmpty(c.toolsNotCalled())) {
            if (tools.contains(t)) {
                out.add("tool called: " + t);
            }
        }
        return out;
    }

    private static List<String> orEmpty(List<String> list) {
        return list == null ? List.of() : list;
    }
}
