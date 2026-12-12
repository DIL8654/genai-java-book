package dev.handsonai.search;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/** Chapter 7's word-counting ranking, kept here so you can compare it with meaning search side by side. */
public final class KeywordRank {

    private static final Set<String> SKIP = Set.of("the", "and", "for", "how", "can", "you", "are", "our", "not", "but",
            "has", "was", "did", "why", "who", "its", "any", "all", "one", "out", "get", "use", "that", "this", "with",
            "have", "from", "what", "does", "your", "when", "will", "there", "about", "into", "they", "them", "then");

    private KeywordRank() {}

    /** The pieces that share at least one word with the question, best first. The score is the number of matching words. */
    public static List<Hit> rank(String question, List<Chunk> chunks, int k) {
        Set<String> wanted = new HashSet<>(words(question));
        List<Hit> hits = new ArrayList<>();
        for (Chunk c : chunks) {
            int score = 0;
            for (String w : words(c.embeddingInput())) {
                if (wanted.contains(w)) {
                    score++;
                }
            }
            if (score > 0) {
                hits.add(new Hit(c, score));
            }
        }
        hits.sort(Comparator.comparingDouble(Hit::score).reversed()
                .thenComparing(h -> h.chunk().source()).thenComparingInt(h -> h.chunk().index()));
        return hits.subList(0, Math.min(k, hits.size()));
    }

    static List<String> words(String text) {
        List<String> out = new ArrayList<>();
        for (String w : text.toLowerCase().split("[^a-z0-9]+")) {
            if (w.length() >= 3 && !SKIP.contains(w)) {
                out.add(w);
            }
        }
        return out;
    }
}
