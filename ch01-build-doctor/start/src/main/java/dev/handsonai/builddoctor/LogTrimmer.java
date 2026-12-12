package dev.handsonai.builddoctor;

import java.util.Arrays;
import java.util.List;

/**
 * Keeps only the end of a log. Build errors are almost always near the end,
 * and a model can only read a limited amount of text (its context window).
 */
public final class LogTrimmer {

    private LogTrimmer() {}

    public static String keepLast(String log, int maxLines) {
        if (maxLines <= 0) {
            throw new IllegalArgumentException("maxLines must be positive");
        }
        String normalised = log.replace("\r\n", "\n").replaceAll("\n+$", "");
        List<String> lines = Arrays.asList(normalised.split("\n", -1));
        if (lines.size() <= maxLines) {
            return String.join("\n", lines);
        }
        int dropped = lines.size() - maxLines;
        // Tell the model that text is missing, so it does not assume it saw everything.
        return "[... " + dropped + " earlier lines removed ...]\n"
                + String.join("\n", lines.subList(dropped, lines.size()));
    }
}
