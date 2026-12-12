package dev.handsonai.ingest;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Pattern;

/**
 * Turns the raw text of PDF pages into clean paragraphs. A PDF has no paragraphs or headings, only lines placed
 * on pages, so we repair the text: drop headers and footers, join words that were split at the end of a line,
 * and join wrapped lines.
 */
public final class PdfCleaner {

    private static final Pattern HYPHEN_BREAK = Pattern.compile("(\\p{L})-\\n(\\p{Ll})");

    private PdfCleaner() {}

    /**
     * The lab. Remove from every page the lines that repeat on at least half of the pages (headers and footers).
     * Rules:
     * - Compare lines after trimming them and replacing each run of digits with '#', so "Page 1 of 3" and
     *   "Page 2 of 3" count as the same line.
     * - A line is a header or footer when its comparison form appears on at least max(2, ceil(pages / 2)) pages.
     *   Count each page once, even if the line appears twice on it.
     * - Keep all other lines, and keep their order. With fewer than two pages nothing is removed.
     */
    public static List<String> dropRepeatedLines(List<String> pages) {
        int threshold = Math.max(2, (pages.size() + 1) / 2);
        Map<String, Integer> pagesWith = new HashMap<>();
        for (String page : pages) {
            for (String key : page.lines().map(PdfCleaner::key).filter(k -> !k.isEmpty()).distinct().toList()) {
                pagesWith.merge(key, 1, Integer::sum);
            }
        }
        List<String> out = new ArrayList<>();
        for (String page : pages) {
            StringBuilder kept = new StringBuilder();
            for (String line : page.lines().toList()) {
                String key = key(line);
                if (key.isEmpty() || pagesWith.getOrDefault(key, 0) < threshold) {
                    kept.append(line).append('\n');
                }
            }
            out.add(kept.toString());
        }
        return out;
    }

    private static String key(String line) {
        return line.strip().replaceAll("\\d+", "#");
    }

    /** Pages in, clean paragraphs out (separated by one blank line). */
    public static String clean(List<String> pages) {
        String text = String.join("\n", dropRepeatedLines(pages)).replace("\r\n", "\n");
        text = HYPHEN_BREAK.matcher(text).replaceAll("$1$2");
        List<String> paragraphs = new ArrayList<>();
        for (String block : text.split("\\n\\s*\\n")) {
            String joined = block.replaceAll("\\s*\\n\\s*", " ").strip();
            if (!joined.isEmpty()) {
                paragraphs.add(joined);
            }
        }
        return String.join("\n\n", paragraphs);
    }

    public static List<Section> sections(String source, List<String> pages) {
        String text = clean(pages);
        return text.isEmpty() ? List.of() : List.of(new Section(source, text, MarkdownLoader.DEFAULT_PRODUCT));
    }
}
