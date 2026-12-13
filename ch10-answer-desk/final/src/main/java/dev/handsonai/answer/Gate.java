package dev.handsonai.answer;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * The gate decides which search results may go into the prompt. This is where the program learns to say
 * "I do not know": if nothing passes, the model is not asked at all.
 *
 * Three rules, checked in this order for each result:
 * 1. The score must be at least {@code minScore}. A weak match is worse than none.
 * 2. The score must not be more than {@code window} below the best score. A piece far behind the best one
 *    is probably about something else.
 * 3. At most {@code maxPieces} pieces are kept. The best ones win, because the list is best first.
 */
public final class Gate {

    /** Scores are floating-point numbers, so "exactly 0.12 below" can come out a hair over. This forgives that. */
    private static final double EPSILON = 1e-9;

    private Gate() {}

    /**
     * One decision per hit, in the same order as the hits (best first).
     * A kept hit has an empty reason. A dropped hit has a reason that says which rule dropped it.
     */
    public static List<Decision> decide(List<Hit> hits, double minScore, double window, int maxPieces) {
        double best = 0;
        for (Hit h : hits) {
            best = Math.max(best, h.score());
        }
        List<Decision> out = new ArrayList<>();
        int kept = 0;
        for (Hit h : hits) {
            String reason = "";
            if (h.score() < minScore) {
                reason = String.format(Locale.ROOT, "score %.3f is below the minimum %.2f", h.score(), minScore);
            } else if (h.score() < best - window - EPSILON) {
                reason = String.format(Locale.ROOT, "score %.3f is more than %.2f below the best piece", h.score(), window);
            } else if (kept >= maxPieces) {
                reason = "the limit of " + maxPieces + " pieces is reached";
            }
            if (reason.isEmpty()) {
                kept++;
            }
            out.add(new Decision(h, reason.isEmpty(), reason));
        }
        return out;
    }
}
