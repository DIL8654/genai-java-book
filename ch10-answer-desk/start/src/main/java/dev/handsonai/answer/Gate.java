package dev.handsonai.answer;

import java.util.ArrayList;
import java.util.List;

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

    private Gate() {}

    /**
     * One decision per hit, in the same order as the hits (best first).
     * A kept hit has an empty reason. A dropped hit has a reason that says which rule dropped it.
     */
    public static List<Decision> decide(List<Hit> hits, double minScore, double window, int maxPieces) {
        // LAB: write this (book section 10.10).
        // For now it keeps everything, so the program runs, but it never says "not found". The tests tell you what is missing.
        List<Decision> out = new ArrayList<>();
        for (Hit h : hits) {
            out.add(new Decision(h, true, ""));
        }
        return out;
    }
}
