package dev.handsonai.tokenlab;

import java.util.Comparator;
import java.util.List;

/** Compares meaning, as numbers. No model needed: the vectors come in ready-made. */
final class Similarity {

    private Similarity() {}

    /**
     * Cosine similarity: the angle between two vectors, as a number from -1 to 1.
     * 1 means the same direction (same meaning), 0 means unrelated, -1 means opposite.
     */
    static double cosine(float[] a, float[] b) {
        if (a.length != b.length) {
            throw new IllegalArgumentException(
                    "Vectors must have the same length. Were they made by the same model?");
        }
        double dot = 0;
        double lengthA = 0;
        double lengthB = 0;
        for (int i = 0; i < a.length; i++) {
            dot += (double) a[i] * b[i];
            lengthA += (double) a[i] * a[i];
            lengthB += (double) b[i] * b[i];
        }
        // A vector of all zeros points nowhere, so say "unrelated" instead of dividing by zero.
        if (lengthA == 0 || lengthB == 0) {
            return 0;
        }
        return dot / (Math.sqrt(lengthA) * Math.sqrt(lengthB));
    }

    /** The {@code top} candidates closest to the query, best first. */
    static List<Match> rank(float[] query, List<Candidate> candidates, int top) {
        return candidates.stream()
                .map(c -> new Match(c.text(), cosine(query, c.vector())))
                .sorted(Comparator.comparingDouble(Match::score).reversed())
                .limit(top)
                .toList();
    }
}
