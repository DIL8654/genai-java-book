package dev.handsonai.context;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * A deliberately simple ranking: count how often the question's words appear in a document.
 * Chapter 8 replaces it with embeddings. The packer does not care which one you use.
 */
public final class Relevance {

    private static final Set<String> SKIP = Set.of("the", "and", "for", "how", "can", "you", "are", "our", "not", "but", "has", "was",
            "did", "why", "who", "its", "any", "all", "one", "out", "get", "use", "that", "this", "with", "have",
            "from", "what", "does", "your", "when", "will", "there", "about", "into", "they", "them", "then",
            "should", "would", "could");

    private Relevance() {}

    /** Documents that share at least one word with the question, best first. Ties go in name order. */
    public static List<Doc> rank(String question, List<Doc> docs) {
        Set<String> wanted = words(question);
        record Scored(Doc doc, int score) {}
        List<Scored> scored = new ArrayList<>();
        for (Doc d : docs) {
            int score = 0;
            for (String w : split(d.name() + " " + d.text())) {
                if (wanted.contains(w)) {
                    score++;
                }
            }
            if (score > 0) {
                scored.add(new Scored(d, score));
            }
        }
        scored.sort(Comparator.comparingInt(Scored::score).reversed().thenComparing(s -> s.doc().name()));
        return scored.stream().map(Scored::doc).toList();
    }

    /** The question's own words: lower case, at least three letters, and not a common filler word. */
    static Set<String> words(String text) {
        return new HashSet<>(split(text));
    }

    /** Every usable word in the text, in order, repeats included. */
    static List<String> split(String text) {
        List<String> out = new ArrayList<>();
        for (String w : text.toLowerCase().split("[^a-z0-9]+")) {
            if (w.length() >= 3 && !SKIP.contains(w)) {
                out.add(w);
            }
        }
        return out;
    }
}
