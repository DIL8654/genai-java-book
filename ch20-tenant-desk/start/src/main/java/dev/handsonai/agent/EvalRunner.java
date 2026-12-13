package dev.handsonai.agent;

import java.util.ArrayList;
import java.util.List;

/** Run every case through the system, check each run, and collect a report. One broken case never stops the others. */
public final class EvalRunner {

    private EvalRunner() {}

    /** @param judge optional: used only for cases that have a {@code reference}. May be null. */
    public static EvalReport run(String name, List<EvalCase> cases, EvalSystem system, Judge judge) {
        List<EvalResult> results = new ArrayList<>();
        for (EvalCase c : cases) {
            Observed o;
            try {
                o = system.run(c);
            } catch (RuntimeException e) {
                o = new Observed(null, "ERROR", String.valueOf(e.getMessage()), List.of());
            }
            List<String> failures = new ArrayList<>();
            if (o.status().equals("ERROR")) {
                failures.add("error: " + o.text());
            }
            failures.addAll(EvalChecker.failures(c, o));
            if (judge != null && c.reference() != null && !o.status().equals("ERROR")) {
                Judge.Verdict v = judge.judge(c.question(), c.reference(), o.text());
                if (v.kind() == Judge.Kind.FAIL) {
                    failures.add("judge: " + v.reason());
                } else if (v.kind() == Judge.Kind.UNSURE) {
                    failures.add("judge unsure: " + v.reason());
                }
            }
            results.add(new EvalResult(c.id(), c.tags(), failures.isEmpty(), List.copyOf(failures), o));
        }
        return new EvalReport(name, List.copyOf(results));
    }
}
