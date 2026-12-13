package dev.handsonai.answer;

import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Reads the source labels that the model wrote into its answer, such as [S1] or [S1, S3]. */
public final class Citations {

    private static final Pattern GROUP = Pattern.compile("\\[\\s*(S\\d+(?:\\s*[,;]\\s*S\\d+)*)\\s*]", Pattern.CASE_INSENSITIVE);
    private static final Pattern LABEL = Pattern.compile("S\\d+", Pattern.CASE_INSENSITIVE);

    private Citations() {}

    /** The labels in the answer, in upper case, each once, in the order they first appear. */
    public static List<String> labels(String answer) {
        Set<String> found = new LinkedHashSet<>();
        Matcher group = GROUP.matcher(answer);
        while (group.find()) {
            Matcher label = LABEL.matcher(group.group(1));
            while (label.find()) {
                found.add(label.group().toUpperCase(Locale.ROOT));
            }
        }
        return List.copyOf(found);
    }
}
