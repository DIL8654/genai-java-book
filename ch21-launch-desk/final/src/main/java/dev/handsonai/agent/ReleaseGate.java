package dev.handsonai.agent;

import java.util.ArrayList;
import java.util.List;

/**
 * THE LAB OF CHAPTER 19. The last question before a new version goes out: yes or no, and why. The answer comes from two
 * evaluation reports (chapter 15): the version that runs now (the baseline) and the new one (the candidate). A "no" must
 * name every reason, so that a person can fix them all in one go.
 *
 * <p>Use {@link EvalCompare#compare(EvalReport, EvalReport)} for the numbers. Check five rules and collect a reason for each
 * rule that fails, in THIS order, with THESE words (the numbers are whole numbers, rounded with {@link Math#round(double)}):
 * <ol>
 *   <li>too few cases: the candidate has fewer cases than {@code minCases}.<br>
 *       {@code "too few cases: 3 (need at least 10)"}</li>
 *   <li>removed cases: some case of the baseline is not in the candidate (deleting a failing case must not pass a release).<br>
 *       {@code "cases removed: a, b"} (ids in the order of {@code Diff.removed()})</li>
 *   <li>regressions: more of them than {@code maxRegressions}.<br>
 *       {@code "2 regression(s): a, b"}</li>
 *   <li>pass rate: the candidate rate is below {@code minPassRate}.<br>
 *       {@code "pass rate 70% is below the minimum 80%"}</li>
 *   <li>drop: the baseline rate minus the candidate rate is more than {@code maxDrop} (allow a tiny rounding error of 1e-9).<br>
 *       {@code "pass rate fell by 12 points (limit 5)"}</li>
 * </ol>
 * The decision is "go" only when there is no reason.
 */
public final class ReleaseGate {

    /** @param go true: the new version may go out; reasons: why not (empty when go) */
    public record Decision(boolean go, List<String> reasons) {}

    private ReleaseGate() {}

    public static Decision decide(EvalReport baseline, EvalReport candidate, ReleaseSettings settings) {
        EvalCompare.Diff diff = EvalCompare.compare(baseline, candidate);
        List<String> reasons = new ArrayList<>();
        if (candidate.total() < settings.minCases()) {
            reasons.add("too few cases: " + candidate.total() + " (need at least " + settings.minCases() + ")");
        }
        if (!diff.removed().isEmpty()) {
            reasons.add("cases removed: " + String.join(", ", diff.removed()));
        }
        if (diff.regressions().size() > settings.maxRegressions()) {
            reasons.add(diff.regressions().size() + " regression(s): " + String.join(", ", diff.regressions()));
        }
        if (diff.candidateRate() < settings.minPassRate()) {
            reasons.add("pass rate " + Math.round(diff.candidateRate() * 100) + "% is below the minimum "
                    + Math.round(settings.minPassRate() * 100) + "%");
        }
        double fall = diff.baseRate() - diff.candidateRate();
        if (fall > settings.maxDrop() + 1e-9) {
            reasons.add("pass rate fell by " + Math.round(fall * 100) + " points (limit " + Math.round(settings.maxDrop() * 100) + ")");
        }
        return new Decision(reasons.isEmpty(), reasons);
    }
}
