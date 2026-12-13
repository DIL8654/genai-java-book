package dev.handsonai.agent;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Compare two runs of the same evaluation set: the one before a change (the baseline) and the one after (the
 * candidate). A change is only an improvement if nothing that worked before is broken, so the list of regressions
 * matters more than the pass rate.
 */
public final class EvalCompare {

    /** regressions passed before and fail now; fixed failed before and pass now; added/removed are ids in only one run. */
    public record Diff(List<String> regressions, List<String> fixed, List<String> added, List<String> removed,
                       double baseRate, double candidateRate) {
        public boolean clean() {
            return regressions.isEmpty();
        }
    }

    private EvalCompare() {}

    public static Diff compare(EvalReport base, EvalReport candidate) {
        Map<String, Boolean> before = new HashMap<>();
        for (EvalResult r : base.results()) {
            before.put(r.id(), r.passed());
        }
        List<String> regressions = new ArrayList<>();
        List<String> fixed = new ArrayList<>();
        List<String> added = new ArrayList<>();
        Map<String, Boolean> after = new HashMap<>();
        for (EvalResult r : candidate.results()) {
            after.put(r.id(), r.passed());
            Boolean was = before.get(r.id());
            if (was == null) {
                added.add(r.id());
            } else if (was && !r.passed()) {
                regressions.add(r.id());
            } else if (!was && r.passed()) {
                fixed.add(r.id());
            }
        }
        List<String> removed = new ArrayList<>();
        for (EvalResult r : base.results()) {
            if (!after.containsKey(r.id())) {
                removed.add(r.id());
            }
        }
        return new Diff(regressions, fixed, added, removed, base.passRate(), candidate.passRate());
    }

    /** A short text for a person: the two rates, then the ids in each group. */
    public static String render(Diff d) {
        StringBuilder sb = new StringBuilder();
        sb.append(String.format("pass rate: %.0f%% -> %.0f%%%n", d.baseRate() * 100, d.candidateRate() * 100));
        sb.append("regressions (passed before, fail now): ").append(list(d.regressions())).append("\n");
        sb.append("fixed (failed before, pass now): ").append(list(d.fixed())).append("\n");
        if (!d.added().isEmpty()) {
            sb.append("new cases: ").append(list(d.added())).append("\n");
        }
        if (!d.removed().isEmpty()) {
            sb.append("cases that are gone: ").append(list(d.removed())).append("\n");
        }
        sb.append(d.clean() ? "RESULT: no regressions" : "RESULT: " + d.regressions().size() + " regression(s)").append("\n");
        return sb.toString();
    }

    private static String list(List<String> ids) {
        return ids.isEmpty() ? "none" : String.join(", ", ids);
    }
}
