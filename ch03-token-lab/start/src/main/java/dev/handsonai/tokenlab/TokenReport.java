package dev.handsonai.tokenlab;

import java.util.List;
import java.util.Locale;
import java.util.stream.Collectors;

/** Turns token numbers into lines a person can read. No model needed. */
final class TokenReport {

    private TokenReport() {}

    /** Pieces joined with "|", so you can see where each token starts. Newlines show as \n. */
    static String pieces(List<String> pieces) {
        return pieces.stream()
                .map(p -> p.replace("\r", "").replace("\n", "\\n").replace("\t", "\\t"))
                .collect(Collectors.joining("|"));
    }

    /** For example: "14 tokens, 52 characters, 3.7 characters per token". */
    static String summary(String text, int tokens) {
        if (tokens == 0) {
            return "0 tokens, 0 characters";
        }
        double perToken = (double) text.length() / tokens;
        return String.format(Locale.ROOT, "%d tokens, %d characters, %.1f characters per token",
                tokens, text.length(), perToken);
    }

    /** Our estimate next to the number the model reported. */
    static String compare(int estimate, Integer reported) {
        if (reported == null || reported <= 0) {
            return "estimate " + estimate + ", the model reported no usage";
        }
        int diff = Math.abs(estimate - reported);
        long percent = Math.round(100.0 * diff / reported);
        return "estimate " + estimate + ", model reported " + reported + ": off by " + diff + " (" + percent + "%)";
    }
}
