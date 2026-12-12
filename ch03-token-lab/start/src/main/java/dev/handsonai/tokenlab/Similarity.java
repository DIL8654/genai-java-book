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
        // TODO (lab, section 3.11):
        // 1. Throw an IllegalArgumentException if the two vectors have different lengths.
        // 2. Loop once, adding up: the dot product, and the squared length of each vector.
        // 3. If either squared length is 0, return 0.
        // 4. Return dot / (sqrt(lengthA) * sqrt(lengthB)).
        throw new UnsupportedOperationException("Write cosine, then run: ./gradlew test (in start/)");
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
